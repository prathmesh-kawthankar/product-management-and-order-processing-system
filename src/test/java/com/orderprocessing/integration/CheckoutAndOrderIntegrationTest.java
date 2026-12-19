package com.orderprocessing.integration;

import com.orderprocessing.entity.Category;
import com.orderprocessing.entity.Inventory;
import com.orderprocessing.entity.Role;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.RoleName;
import com.orderprocessing.repository.AddressRepository;
import com.orderprocessing.repository.CartRepository;
import com.orderprocessing.repository.CategoryRepository;
import com.orderprocessing.repository.InventoryRepository;
import com.orderprocessing.repository.OrderRepository;
import com.orderprocessing.repository.ProductRepository;
import com.orderprocessing.repository.RoleRepository;
import com.orderprocessing.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CheckoutAndOrderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CartRepository cartRepository;
    @Autowired
    private AddressRepository addressRepository;
    @Autowired
    private InventoryRepository inventoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String buyer1Token;
    private String buyer2Token;
    private String adminToken;
    private String superAdminToken;
    private Category category;

    @BeforeEach
    void setUp() throws Exception {
        orderRepository.deleteAll();
        cartRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        createUser("Buyer One", "buyer1@example.com", "Password123!", RoleName.USER);
        createUser("Buyer Two", "buyer2@example.com", "Password123!", RoleName.USER);
        createUser("Order Admin", "orderadmin@example.com", "Password123!", RoleName.ADMIN);
        createUser("Order SuperAdmin", "ordersuper@example.com", "Password123!", RoleName.SUPER_ADMIN);

        buyer1Token = login("buyer1@example.com", "Password123!");
        buyer2Token = login("buyer2@example.com", "Password123!");
        adminToken = login("orderadmin@example.com", "Password123!");
        superAdminToken = login("ordersuper@example.com", "Password123!");

        category = categoryRepository.save(new Category("Office", "Office gear"));
    }

    @Test
    void checkoutRejectsEmptyCartAndUnownedAddress() throws Exception {
        Long buyer1AddressId = createAddress(buyer1Token, "Buyer One");
        Long buyer2AddressId = createAddress(buyer2Token, "Buyer Two");

        // Empty cart rejected
        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + buyer1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + buyer1AddressId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("EMPTY_CART"));

        // Unowned address rejected even with item in cart
        Long productId = createProduct("PEN-01", "Fountain Pen", 15.00, 10);
        addToCart(buyer1Token, productId, 1);

        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + buyer1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + buyer2AddressId + "}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void failedCheckoutRollsBackAllInventoryChangesAndKeepsCartIntact() throws Exception {
        Long addressId = createAddress(buyer1Token, "Buyer One");
        Long p1 = createProduct("DESK-01", "Standing Desk", 300.00, 10);
        Long p2 = createProduct("CHAIR-01", "Ergonomic Chair", 200.00, 5);

        addToCart(buyer1Token, p1, 3);
        addToCart(buyer1Token, p2, 4);

        // Admin lowers stock of p2 to 2 after item was added to cart (stale cart scenario)
        mockMvc.perform(put("/api/admin/inventory/" + p2)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableQuantity\":2}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + buyer1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_INVENTORY"));

        // Verify atomic rollback: p1 inventory untouched (still 10), p2 still 2, 0 orders created, cart untouched
        Inventory inv1 = inventoryRepository.findByProductId(p1).orElseThrow();
        Inventory inv2 = inventoryRepository.findByProductId(p2).orElseThrow();
        assertEquals(10, inv1.getAvailableQuantity());
        assertEquals(2, inv2.getAvailableQuantity());
        assertEquals(0, orderRepository.count());

        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + buyer1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void disabledProductCannotBeCheckedOutAfterBeingAddedToCart() throws Exception {
        Long addressId = createAddress(buyer1Token, "Buyer One");
        Long productId = createProduct("LAMP-01", "Desk Lamp", 45.00, 6);
        addToCart(buyer1Token, productId, 2);

        // Admin disables product after it was added to cart
        mockMvc.perform(patch("/api/admin/products/" + productId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + buyer1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PRODUCT_UNAVAILABLE"));

        assertEquals(6, inventoryRepository.findByProductId(productId).orElseThrow().getAvailableQuantity());
        assertEquals(0, orderRepository.count());
    }

    @Test
    void successfulCheckoutUsesCurrentServerPriceDecrementsInventoryClearsCartAndEnforcesOrderAccess() throws Exception {
        Long addressId = createAddress(buyer1Token, "Buyer One");
        Long p1 = createProduct("MON-01", "4K Monitor", 400.00, 5);
        Long p2 = createProduct("HUB-01", "USB-C Hub", 50.00, 10);

        addToCart(buyer1Token, p1, 2);
        addToCart(buyer1Token, p2, 3);

        // Admin updates p1 price before checkout; checkout must use server-side current price
        mockMvc.perform(patch("/api/admin/products/" + p1 + "/price")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":425.00}"))
                .andExpect(status().isOk());

        MvcResult checkoutResult = mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + buyer1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.totalAmount").value(1000.00))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.shippingAddress.fullName").value("Buyer One"))
                .andReturn();

        Long orderId = objectMapper.readTree(checkoutResult.getResponse().getContentAsString()).get("id").asLong();

        // Inventory decremented accurately
        assertEquals(3, inventoryRepository.findByProductId(p1).orElseThrow().getAvailableQuantity());
        assertEquals(7, inventoryRepository.findByProductId(p2).orElseThrow().getAvailableQuantity());

        // Cart cleared
        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + buyer1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalQuantity").value(0));

        // Buyer 1 can view own order history and detail
        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + buyer1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/orders/" + orderId)
                        .header("Authorization", "Bearer " + buyer1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId));

        // Buyer 2 cannot view Buyer 1's order (IDOR)
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header("Authorization", "Bearer " + buyer2Token))
                .andExpect(status().isNotFound());

        // SUPER_ADMIN can view all orders and filter by status
        mockMvc.perform(get("/api/super-admin/orders")
                        .param("status", "PLACED")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/super-admin/orders/" + orderId)
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId));
    }

    @Test
    void concurrentCheckoutDoesNotOversellStock() throws Exception {
        Long addr1 = createAddress(buyer1Token, "Buyer One");
        Long addr2 = createAddress(buyer2Token, "Buyer Two");
        Long scarceProduct = createProduct("LTD-01", "Limited Edition Keyboard", 150.00, 1);

        addToCart(buyer1Token, scarceProduct, 1);
        addToCart(buyer2Token, scarceProduct, 1);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        List<Callable<Integer>> tasks = List.of(
                () -> attemptCheckout(buyer1Token, addr1, ready, start),
                () -> attemptCheckout(buyer2Token, addr2, ready, start)
        );

        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> task : tasks) {
            futures.add(executor.submit(task));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get(10, TimeUnit.SECONDS));
        }
        executor.shutdown();

        long createdCount = statuses.stream().filter(s -> s == 201).count();
        long failedCount = statuses.stream().filter(s -> s != 201).count();

        assertEquals(1L, createdCount, "Exactly one concurrent checkout should succeed, statuses=" + statuses);
        assertEquals(1L, failedCount, "Second concurrent checkout must fail without overselling, statuses=" + statuses);
        assertEquals(0, inventoryRepository.findByProductId(scarceProduct).orElseThrow().getAvailableQuantity());
        assertEquals(1, orderRepository.count());
    }

    private int attemptCheckout(String token, Long addressId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        return mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addressId\":" + addressId + "}"))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private Long createAddress(String token, String fullName) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", fullName,
                "phone", "555-0100",
                "line1", "789 Market St",
                "city", "Denver",
                "state", "CO",
                "postalCode", "80202",
                "country", "USA",
                "defaultAddress", true
        ));
        MvcResult result = mockMvc.perform(post("/api/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createProduct(String sku, String name, double price, int stock) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "sku", sku,
                "name", name,
                "description", name + " desc",
                "price", price,
                "categoryId", category.getId(),
                "initialQuantity", stock,
                "enabled", true
        ));
        MvcResult result = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void addToCart(String token, Long productId, int quantity) throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"quantity\":" + quantity + "}"))
                .andExpect(status().isOk());
    }

    private void createUser(String fullName, String email, String rawPassword, RoleName roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        userRepository.save(new User(fullName, email, passwordEncoder.encode(rawPassword), role));
    }

    private String login(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("accessToken").asText();
    }
}
