package vn.iotstar;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.dto.RegisterDTO;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.entity.User;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.*;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class ShopApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserService userService;

    @Autowired
    private ProductService productService;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private CloudinaryService cloudinaryService;

    @Test
    void fullAuthOtpAndForgotPasswordFlowWorks() {
        // 1. Register + send OTP
        RegisterDTO reg = new RegisterDTO();
        reg.setUsername("newuser");
        reg.setEmail("newuser@test.com");
        reg.setFullName("New User");
        reg.setPassword("123456");
        reg.setConfirmPassword("123456");

        authService.register(reg);

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtp(eq("newuser@test.com"), otpCaptor.capture(), any());
        String registerOtp = otpCaptor.getValue();
        assertThat(registerOtp).hasSize(6);

        // User should still be disabled before OTP verification
        User saved = userRepository.findByUsername("newuser").orElseThrow();
        assertThat(saved.isEnabled()).isFalse();

        // 2. Verify OTP -> enables user
        assertThat(authService.verifyRegister("newuser@test.com", registerOtp)).isTrue();
        assertThat(userRepository.findByUsername("newuser").orElseThrow().isEnabled()).isTrue();

        // 3. Forgot password + Reset password with OTP
        reset(emailService);
        authService.forgotPassword("newuser@test.com");
        verify(emailService).sendOtp(eq("newuser@test.com"), otpCaptor.capture(), any());
        String resetOtp = otpCaptor.getValue();

        assertThat(authService.verifyResetOtp("newuser@test.com", resetOtp)).isTrue();
        authService.resetPassword("newuser@test.com", "newpass123");
    }

    @Test
    void adminAndUserAccessControlAndProductCrudSearchPaginationWork() throws Exception {
        when(cloudinaryService.upload(any()))
                .thenReturn(new CloudinaryUploadResult("https://res.cloudinary.com/demo/image/upload/p1.png", "shop/products/p1"));

        // Dashboard accessible publicly
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dashboard")));

        // Normal user login
        MvcResult userLogin = mockMvc.perform(formLogin("/login")
                        .user("username", "trungnh")
                        .password("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();
        MockHttpSession userSession = (MockHttpSession) userLogin.getRequest().getSession(false);

        // Normal user cannot access /users (403)
        mockMvc.perform(get("/users").session(userSession))
                .andExpect(status().isForbidden());

        // Normal user can create product with image upload
        MockMultipartFile imageFile = new MockMultipartFile(
                "image", "phone.png", "image/png", new byte[]{1, 2, 3, 4});
        mockMvc.perform(multipart("/products/create")
                        .file(imageFile)
                        .param("name", "Điện thoại Oppo A95")
                        .param("description", "Smartphone test")
                        .param("price", "6500000")
                        .with(csrf())
                        .session(userSession))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/products"));

        // Product list + search + pagination works
        mockMvc.perform(get("/products").param("keyword", "Oppo").session(userSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Oppo A95")));

        // Admin login & access /users showing productCount
        MvcResult adminLogin = mockMvc.perform(formLogin("/login")
                        .user("username", "admin")
                        .password("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);

        mockMvc.perform(get("/users").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("trungnh")));

        // Verify counts & MapStruct mapping
        User trung = userRepository.findByUsername("trungnh").orElseThrow();
        assertThat(userService.countProducts(trung.getId())).isGreaterThanOrEqualTo(1L);
        assertThat(productService.countByUser(trung.getId())).isGreaterThanOrEqualTo(1L);
        UserDTO trungDto = userService.findById(trung.getId());
        assertThat(trungDto.getRoleName()).isEqualTo("ROLE_USER");
        assertThat(trungDto.getProductCount()).isGreaterThanOrEqualTo(1L);

        // Verify ProductDTO update + delete cleans Cloudinary
        ProductDTO first = productService.findAll("Oppo", 0, 5).getContent().get(0);
        first.setPrice(new BigDecimal("6990000.00"));
        productService.update(first.getId(), first, null);
        productService.delete(first.getId());
        verify(cloudinaryService).delete("shop/products/p1");
    }
}
