package com.camerarental.controller;

import com.camerarental.config.AuthInterceptor;
import com.camerarental.entity.User;
import com.camerarental.service.AuthService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

@Controller
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/login")
    public String loginPage(HttpSession session, Model model) {
        if (session.getAttribute(AuthInterceptor.SESSION_USER_KEY) != null) {
            return "redirect:/";
        }
        model.addAttribute("selectedRole", "ADMIN");
        return "login";
    }

    @PostMapping("/login")
    public String doLogin(@RequestParam String username,
                          @RequestParam String password,
                          @RequestParam(value = "selectedRole", defaultValue = "ADMIN") String selectedRole,
                          HttpSession session,
                          Model model) {
        Optional<User> userOpt = authService.authenticate(username, password);
        if (userOpt.isEmpty()) {
            String err = "Tên đăng nhập hoặc mật khẩu không chính xác (hoặc tài khoản đã bị khóa)!";
            model.addAttribute("error", err);
            model.addAttribute("errorMessage", err);
            model.addAttribute("username", username);
            model.addAttribute("selectedRole", selectedRole);
            return "login";
        }

        User user = userOpt.get();
        // Kiểm tra đúng vai trò đã chọn (Admin chỉ cho Admin, Nhân viên chỉ cho Nhân viên)
        if ("ADMIN".equalsIgnoreCase(selectedRole) && user.getRole() != User.Role.ADMIN) {
            String err = "Bạn đang chọn vai trò Admin (Toàn quyền) — Không thể đăng nhập bằng tài khoản Nhân viên!";
            model.addAttribute("error", err);
            model.addAttribute("errorMessage", err);
            model.addAttribute("username", username);
            model.addAttribute("selectedRole", "ADMIN");
            return "login";
        }

        if ("STAFF".equalsIgnoreCase(selectedRole) && user.getRole() != User.Role.STAFF) {
            String err = "Bạn đang chọn vai trò Nhân viên (Lễ tân) — Chỉ tài khoản Nhân viên mới được phép đăng nhập ở chế độ này!";
            model.addAttribute("error", err);
            model.addAttribute("errorMessage", err);
            model.addAttribute("username", username);
            model.addAttribute("selectedRole", "STAFF");
            return "login";
        }

        session.setAttribute(AuthInterceptor.SESSION_USER_KEY, user);
        return "redirect:/";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }
}
