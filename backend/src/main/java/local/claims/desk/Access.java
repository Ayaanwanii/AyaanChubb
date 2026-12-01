package local.claims.desk;

import java.util.Map;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.bind.annotation.*;

@Configuration
class Access {
    @Bean UserDetailsService demoUsers() {
        var users = new InMemoryUserDetailsManager();
        for (var name : new String[]{"alex","sam","mira","lee"}) {
            boolean staff = name.equals("mira") || name.equals("lee");
            users.createUser(User.withUsername(name).password("{noop}demo-" + name)
                .roles(staff ? "STAFF" : "CLAIMANT").build());
        }
        return users;
    }

    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        // The demo client sends credentials explicitly on every API call.
        // Keep browser CSRF protection for ambient browser credentials.
        return http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(c -> c.csrfTokenRepository(org.springframework.security.web.csrf.CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler()))
            .authorizeHttpRequests(a -> a.requestMatchers("/api/health","/api/csrf","/error").permitAll()
                .requestMatchers("/api/staff/**").hasRole("STAFF").anyRequest().authenticated())
            .httpBasic(b -> b.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .build();
    }
}

@RestController
class SessionController {
    @GetMapping("/api/health") Map<String,String> health() { return Map.of("status","up"); }
    @GetMapping("/api/csrf") Map<String,String> token(org.springframework.security.web.csrf.CsrfToken token) {
        return Map.of("token", token.getToken());
    }
    @GetMapping("/api/me") Map<String,String> me(org.springframework.security.core.Authentication auth) {
        return Map.of("name",auth.getName(),"role", auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_STAFF")) ? "STAFF" : "CLAIMANT");
    }
}
