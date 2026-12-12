package vn.iotstar.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import vn.iotstar.mapper.UserMapper;
import vn.iotstar.repository.UserRepository;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        if (authentication != null && authentication.isAuthenticated()) {
            userRepository.findByEmailWithRole(authentication.getName())
                    .map(userMapper::toDto)
                    .ifPresent(dto -> model.addAttribute("currentUser", dto));
        }
        return "home";
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        if (authentication != null) {
            userRepository.findByEmailWithRole(authentication.getName())
                    .map(userMapper::toDto)
                    .ifPresent(dto -> model.addAttribute("currentUser", dto));
        }
        model.addAttribute("userCount", userRepository.count());
        return "dashboard";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }
}
