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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndRbacIntegrationTest {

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

    private String userToken;
    private String adminToken;
    private String superAdminToken;
    private User normalUser;
    private User superAdminUser;

    @BeforeEach
    void setUp() throws Exception {
        orderRepository.deleteAll();
        cartRepository.deleteAll();
        addressRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        normalUser = createUser("Normal User", "user@example.com", "Password123!", RoleName.USER);
        createUser("Admin User", "admin@example.com", "Password123!", RoleName.ADMIN);
        superAdminUser = createUser("Super Admin", "superadmin@example.com", "Password123!", RoleName.SUPER_ADMIN);

        userToken = login("user@example.com", "Password123!");
        adminToken = login("admin@example.com", "Password123!");
        superAdminToken = login("superadmin@example.com", "Password123!");
    }

    @Test
    void publicRegistrationAssignsUserRoleAndRejectsDuplicatesAndInvalidInput() throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of(
                "fullName", "New Customer",
                "email", "newbuyer@example.com",
                "password", "SecurePass123"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_RESOURCE"));

        String invalidPayload = objectMapper.writeValueAsString(Map.of(
                "fullName", "",
                "email", "not-an-email",
                "password", "short"
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void disabledUserCannotLoginOrUseExistingToken() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));

        String disableBody = objectMapper.writeValueAsString(Map.of(
                "fullName", normalUser.getFullName(),
                "enabled", false
        ));
        mockMvc.perform(put("/api/super-admin/users/" + normalUser.getId())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(disableBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized());

        String loginBody = objectMapper.writeValueAsString(Map.of(
                "email", "user@example.com",
                "password", "Password123!"
        ));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCOUNT_DISABLED"));
    }

    @Test
    void roleRestrictionsAreEnforcedForUserAdminAndSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());

        // USER cannot access ADMIN or SUPER_ADMIN endpoints
        mockMvc.perform(get("/api/admin/products")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/super-admin/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/super-admin/categories")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Books\"}"))
                .andExpect(status().isForbidden());

        // ADMIN can access ADMIN endpoints, but cannot access SUPER_ADMIN endpoints
        mockMvc.perform(get("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/super-admin/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/super-admin/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Books\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/super-admin/orders")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // SUPER_ADMIN can manage categories, users, roles, and also access ADMIN endpoints
        mockMvc.perform(get("/api/admin/products")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/super-admin/users/" + normalUser.getId() + "/role")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // SUPER_ADMIN cannot demote or disable self
        mockMvc.perform(put("/api/super-admin/users/" + superAdminUser.getId() + "/role")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"USER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_OPERATION"));
    }

    @Test
    void superAdminCategoryCrudAndReferentialIntegrityConflict() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/super-admin/categories")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Home Appliances\",\"description\":\"Kitchen and home\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Home Appliances"))
                .andReturn();

        Long categoryId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/super-admin/categories/" + categoryId)
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Appliances\",\"description\":\"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Appliances"));

        // Assign a product via Admin endpoint, then verify category deletion is rejected with 409 Conflict
        String createProductBody = objectMapper.writeValueAsString(Map.of(
                "sku", "APP-001",
                "name", "Toaster",
                "description", "2-slice toaster",
                "price", 39.99,
                "categoryId", categoryId,
                "initialQuantity", 5,
                "enabled", true
        ));
        mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createProductBody))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/super-admin/categories/" + categoryId)
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        Category emptyCategory = categoryRepository.save(new Category("Temporary", "Empty"));
        mockMvc.perform(delete("/api/super-admin/categories/" + emptyCategory.getId())
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isNoContent());
    }

    private User createUser(String fullName, String email, String rawPassword, RoleName roleName) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        return userRepository.save(new User(fullName, email, passwordEncoder.encode(rawPassword), role));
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
