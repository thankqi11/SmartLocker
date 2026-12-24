package vn.smartlocker.config;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import vn.smartlocker.dao.AccountDao;
import vn.smartlocker.model.Models.Account;

import jakarta.servlet.DispatcherType;

@Configuration
public class SecurityConfig {
    public static final String FAILED_LOGIN_EMAIL = SecurityConfig.class.getName() + ".failedLoginEmail";

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(10); }

    @Bean
    UserDetailsService accounts(AccountDao dao) {
        return email -> dao.find(email.strip().toLowerCase(Locale.ROOT)).filter(a -> !a.passwordHash().startsWith("!guest:")).map(Viewer::new)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản."));
    }

    @Bean
    SecurityFilterChain filters(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                .requestMatchers("/terminal", "/terminal/**", "/guest", "/guest/**", "/live").permitAll()
                .requestMatchers("/chat/ask", "/locker-sw.js", "/css/**", "/js/**", "/fonts/**", "/login", "/register", "/error").permitAll()
                .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                .requestMatchers("/", "/support", "/support/**").hasAnyRole("ADMIN", "CUSTOMER", "GUEST")
                .requestMatchers("/find", "/reserve").hasRole("CUSTOMER")
                .requestMatchers("/rentals", "/rentals/**", "/payments/**").hasAnyRole("CUSTOMER", "GUEST")
                .anyRequest().denyAll())
                .formLogin(form -> form.loginPage("/login").usernameParameter("email")
                        .failureHandler((request, response, exception) -> {
                            String email = request.getParameter("email");
                            request.getSession().setAttribute(FAILED_LOGIN_EMAIL,
                                    email != null && email.length() <= 255 ? email.strip() : null);
                            response.sendRedirect(request.getContextPath() + "/login?error");
                        })
                        .successHandler((request, response, authentication) -> {
                            Viewer viewer = (Viewer) authentication.getPrincipal();
                            response.sendRedirect(request.getContextPath() + (viewer.admin() ? "/admin" : "/"));
                        }).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; img-src 'self' data:; style-src 'self';"
                                        + " base-uri 'self'; form-action 'self'; frame-ancestors 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .build();
    }

    public static final class Viewer implements UserDetails, CredentialsContainer {
        private final int id;
        private final String email;
        private final String name;
        private final String role;
        private String password;

        public Viewer(Account account) {
            this.id = account.id();
            this.email = account.email();
            this.name = account.name();
            this.role = account.passwordHash().startsWith("!guest:") ? "GUEST" : account.role();
            this.password = account.passwordHash();
        }

        public int id() { return id; }
        public String name() { return name; }
        public boolean guest() { return role.equals("GUEST"); }
        public boolean admin() { return role.equals("ADMIN"); }
        @Override public String getUsername() { return email; }
        @Override public String getPassword() { return password; }
        @Override public void eraseCredentials() { password = null; }
        @Override public Collection<? extends GrantedAuthority> getAuthorities() {
            return List.of(new SimpleGrantedAuthority("ROLE_" + role));
        }
    }
}
