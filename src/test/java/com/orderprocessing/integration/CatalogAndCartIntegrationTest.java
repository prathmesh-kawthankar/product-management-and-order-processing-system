package com.orderprocessing.integration;

import com.orderprocessing.entity.Category;
import com.orderprocessing.entity.Role;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.RoleName;
import com.orderprocessing.repository.AddressRepository;
import com.orderprocessing.repository.CartRepository;
import com.orderprocessing.repository.CategoryRepository;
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

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogAndCartIntegrationTest {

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
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String buyerAToken;
    private String buyerBToken;
    private String adminToken;
    private Category electronics;
    private Category peripherals;

    @BeforeEach
    void setUp() throws Exception {
        orderRepository.deleteAll();
        cartRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        createUser("Buyer A", "buyera@example.com", "Password123!", RoleName.USER);
        createUser("Buyer B", "buyerb@example.com", "Password123!", RoleName.USER);
        createUser("Catalog Admin", "catadmin@example.com", "Password123!", RoleName.ADMIN);

        buyerAToken = login("buyera@example.com", "Password123!");
        buyerBToken = login("buyerb@example.com", "Password123!");
        adminToken = login("catadmin@example.com", "Password123!");

        electronics = categoryRepository.save(new Category("Electronics", "Electronics"));
        peripherals = categoryRepository.save(new Category("Peripherals", "Computer accessories"));
    }

    @Test
    void adminProductAndInventoryManagementAndUserCatalogFiltering() throws Exception {
        Long laptopId = createProduct("LAP-100", "Laptop Pro", 1299.99, electronics.getId(), 8, true);
        Long hiddenId = createProduct("HID-200", "Hidden Prototype", 99.00, peripherals.getId(), 5, false);

        // Update price, category, and inventory
        mockMvc.perform(patch("/api/admin/products/" + laptopId + "/price")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 1199.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(1199.50));

        mockMvc.perform(patch("/api/admin/products/" + laptopId + "/category")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\": " + peripherals.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(peripherals.getId()));

        mockMvc.perform(put("/api/admin/inventory/" + laptopId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableQuantity\": 12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(12));

        // Negative inventory is rejected
        mockMvc.perform(put("/api/admin/inventory/" + laptopId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availableQuantity\": -3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        // Duplicate SKU is rejected
        String dupSkuBody = objectMapper.writeValueAsString(Map.of(
                "sku", "lap-100",
                "name", "Duplicate Laptop",
                "price", 500.00,
                "categoryId", electronics.getId(),
                "initialQuantity", 2,
                "enabled", true
        ));
        mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dupSkuBody))
                .andExpect(status().isConflict());

        // USER sees categories and enabled products and can filter by category
        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/categories/" + peripherals.getId())
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Peripherals"));

        mockMvc.perform(get("/api/products")
                        .param("categoryId", peripherals.getId().toString())
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(laptopId))
                .andExpect(jsonPath("$.content[0].availableQuantity").value(12));

        // Disabled product is hidden from USER details endpoint
        mockMvc.perform(get("/api/products/" + hiddenId)
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isNotFound());

        // Admin can still view disabled product
        mockMvc.perform(get("/api/admin/products/" + hiddenId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    void cartOperationsValidationAndIdorProtection() throws Exception {
        Long mouseId = createProduct("MSE-10", "Wireless Mouse", 25.00, peripherals.getId(), 5, true);
        Long disabledId = createProduct("DIS-10", "Discontinued Cable", 9.99, peripherals.getId(), 10, false);

        // Reject invalid quantity (0 and negative)
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + mouseId + ",\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + mouseId + ",\"quantity\":-2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        // Reject disabled product
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + disabledId + ",\"quantity\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("PRODUCT_UNAVAILABLE"));

        // Reject quantity exceeding stock
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + mouseId + ",\"quantity\":6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INSUFFICIENT_INVENTORY"));

        // Add valid quantity
        MvcResult addResult = mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + mouseId + ",\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(2))
                .andExpect(jsonPath("$.subtotal").value(50.00))
                .andReturn();

        Long itemId = objectMapper.readTree(addResult.getResponse().getContentAsString())
                .get("items").get(0).get("id").asLong();

        // Buyer B cannot update or delete Buyer A's cart item
        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + buyerBToken))
                .andExpect(status().isNotFound());

        // Buyer A updates and removes item
        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(4))
                .andExpect(jsonPath("$.subtotal").value(100.00));

        mockMvc.perform(delete("/api/cart/items/" + itemId)
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        // Add again and verify DELETE /api/cart clears the cart
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + mouseId + ",\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(1));

        mockMvc.perform(delete("/api/cart")
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart")
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void addressManagementAndOwnershipEnforcement() throws Exception {
        String addressBody = objectMapper.writeValueAsString(Map.of(
                "fullName", "Buyer A",
                "phone", "555-1234",
                "line1", "123 Oak Ave",
                "line2", "Suite 4B",
                "city", "Seattle",
                "state", "WA",
                "postalCode", "98101",
                "country", "USA",
                "defaultAddress", true
        ));

        MvcResult created = mockMvc.perform(post("/api/addresses")
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.defaultAddress").value(true))
                .andReturn();

        Long addressId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Buyer B cannot view, update, or delete Buyer A's address
        mockMvc.perform(get("/api/addresses/" + addressId)
                        .header("Authorization", "Bearer " + buyerBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/addresses/" + addressId)
                        .header("Authorization", "Bearer " + buyerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/addresses/" + addressId)
                        .header("Authorization", "Bearer " + buyerBToken))
                .andExpect(status().isNotFound());

        // Buyer A updates and deletes own address
        String updatedBody = objectMapper.writeValueAsString(Map.of(
                "fullName", "Buyer A Updated",
                "phone", "555-9999",
                "line1", "456 Pine St",
                "city", "Portland",
                "state", "OR",
                "postalCode", "97201",
                "country", "USA",
                "defaultAddress", false
        ));
        mockMvc.perform(put("/api/addresses/" + addressId)
                        .header("Authorization", "Bearer " + buyerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatedBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Portland"));

        mockMvc.perform(delete("/api/addresses/" + addressId)
                        .header("Authorization", "Bearer " + buyerAToken))
                .andExpect(status().isNoContent());
    }

    private Long createProduct(String sku, String name, double price, Long categoryId,
                               int initialQuantity, boolean enabled) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "sku", sku,
                "name", name,
                "description", name + " description",
                "price", price,
                "categoryId", categoryId,
                "initialQuantity", initialQuantity,
                "enabled", enabled
        ));
        MvcResult result = mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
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
