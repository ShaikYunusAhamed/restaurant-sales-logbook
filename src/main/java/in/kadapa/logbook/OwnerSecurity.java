package in.kadapa.logbook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class OwnerSecurity {
    @Bean
    UserDetailsService owner(@Value("${OWNER_USERNAME}") String name,
                             @Value("${OWNER_PASSWORD}") String password) {
        if (name.isBlank() || password.isBlank()) throw new IllegalArgumentException("Set owner credentials");
        var user = User.withUsername(name).password(new BCryptPasswordEncoder().encode(password))
                .roles("OWNER").build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    BCryptPasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth.requestMatchers("/login", "/style.css").permitAll()
                        .anyRequest().hasRole("OWNER"))
                .formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login")).build();
    }
}
