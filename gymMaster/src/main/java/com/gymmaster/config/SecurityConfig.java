package com.gymmaster.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.gymmaster.filter.JwtAuthenticationTokenFilter;

@Configuration
@EnableGlobalMethodSecurity(prePostEnabled = true)
@SuppressWarnings("deprecation")
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    private final JwtAuthenticationTokenFilter jwtAuthenticationTokenFilter;
    private final AuthenticationEntryPoint authenticationEntryPoint;
    private final AccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(
            JwtAuthenticationTokenFilter jwtAuthenticationTokenFilter,
            AuthenticationEntryPoint authenticationEntryPoint,
            AccessDeniedHandler accessDeniedHandler) {
        this.jwtAuthenticationTokenFilter = jwtAuthenticationTokenFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Override
    public AuthenticationManager authenticationManagerBean() throws Exception {
        return super.authenticationManagerBean();
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                .csrf().disable()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .authorizeRequests()
                // Explicit public catalogue routes contain display data only.
                .antMatchers(HttpMethod.GET, "/until/homeslides", "/until/facilities", "/until/coaches",
                        "/until/notices", "/until/getNotice", "/until/courseSlides", "/until/allCourses",
                        "/until/specificCourse", "/until/specificFacility", "/until/venuesInfo",
                        "/until/venuesSlides", "/until/search", "/venue/getById").permitAll()
                .antMatchers(HttpMethod.POST, "/mobile/v1/auth/code", "/mobile/v1/auth/register",
                        "/mobile/v1/auth/reset", "/loginCus/login").permitAll()
                .antMatchers("/health/**", "/actuator/health", "/actuator/info").permitAll()
                .antMatchers("/static/**").permitAll()
                // Admin routes require a separately verified admin session and method permissions.
                .antMatchers("/ops/v1/**").authenticated()
                // Only owner-scoped member operations are exposed.
                .antMatchers(HttpMethod.GET, "/loginCus/logout", "/customer/getuid", "/customer/CheckInformation",
                        "/account/page", "/reservation/getPaid", "/reservation/getUnpaid", "/bill/showall",
                        "/goal/list", "/goal/{gid}").authenticated()
                .antMatchers(HttpMethod.POST, "/customer/update", "/customer/updateGoal", "/goal/add").authenticated()
                .antMatchers(HttpMethod.PUT, "/goal/edit").authenticated()
                .antMatchers(HttpMethod.DELETE, "/goal/delete/**").authenticated()
                .antMatchers("/mobile/v1/**").authenticated()
                // Legacy staff, write and unreviewed routes are closed by default.
                .anyRequest().denyAll()
                .and()
                .addFilterBefore(jwtAuthenticationTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling()
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
                .and()
                .cors();
    }
}
