package com.technus.employee.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.technus.employee.config.SecurityConfig;
import com.technus.employee.entity.AppUser;
import com.technus.employee.exception.GlobalExceptionHandler;
import com.technus.employee.repository.AppUserRepository;
import com.technus.employee.security.JwtAuthenticationFilter;
import com.technus.employee.security.JwtService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppUserRepository userRepository;

    @MockitoBean
    private AuthenticationManager authManager;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void registerNewUserShouldReturn201() throws Exception {
        when(userRepository.existsByUsername("admin")).thenReturn(false);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"secret123\",\"role\":\"ROLE_ADMIN\"}"))
                .andExpect(status().isCreated());

        verify(userRepository).save(any(AppUser.class));
    }

    @Test
    void registerDuplicateUsernameShouldReturn409() throws Exception {
        when(userRepository.existsByUsername("admin")).thenReturn(true);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"secret123\",\"role\":\"ROLE_ADMIN\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void loginValidCredentialsShouldReturnJwtToken() throws Exception {
        UserDetails principal = new User("admin", "encoded", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        when(authManager.authenticate(any())).thenReturn(auth);
        when(jwtService.generateToken(principal)).thenReturn("signed-jwt-token");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("signed-jwt-token"));
    }
}
