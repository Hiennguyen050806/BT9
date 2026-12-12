package vn.iotstar;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.entity.User;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class Springboot19ApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Test
    void mapperAndServiceWork() {
        User user = userRepository.findByUsername("user01").orElseThrow();
        UserDTO dto = userService.findById(user.getId());
        assertThat(dto.getFullName()).isEqualTo("Nguyễn Hữu Trung");
        assertThat(dto.getRoleName()).isEqualTo("ROLE_USER");
    }

    @Test
    void loginWithUsernameAndEmailDisplaysFullNameAndAvatarInHeader() throws Exception {
        // 1. Login by username
        MvcResult usernameLogin = mockMvc.perform(formLogin("/login")
                        .user("username", "user01")
                        .password("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session1 = (MockHttpSession) usernameLogin.getRequest().getSession(false);
        mockMvc.perform(get("/").session(session1))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nguyễn Hữu Trung")))
                .andExpect(content().string(containsString("/images/user.png")));

        // 2. Login by email
        MvcResult emailLogin = mockMvc.perform(formLogin("/login")
                        .user("username", "user01@gmail.com")
                        .password("password", "123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session2 = (MockHttpSession) emailLogin.getRequest().getSession(false);
        mockMvc.perform(get("/").session(session2))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nguyễn Hữu Trung")))
                .andExpect(content().string(containsString("user01@gmail.com")));
    }
}
