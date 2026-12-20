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
                .antMatchers("/customer/register", "/getCaptcha", "/getCaptchaReset",
                        "/loginCus/getEmails", "/loginCus/requestPasswordReset", "/loginCus/resetPassword")
                .denyAll()
                .antMatchers("/bill/pay", "/account/add", "/account/edit", "/account/delete",
                        "/customer/vipMem", "/reservation/add", "/reservation/update").denyAll()
                .antMatchers(HttpMethod.DELETE, "/customer").denyAll()
                .antMatchers("/until/allPosts", "/until/specificPost", "/until/postComment", "/posts/init").denyAll()
                .antMatchers(HttpMethod.POST, "/posts/**", "/file/upload/posts").denyAll()
                .antMatchers("/reservation/page", "/reservation/page/**", "/reservation/find*", "/bill/page/**").hasAuthority("ROLE_ADMIN")
                .antMatchers(HttpMethod.PUT, "/reservation/ban", "/venue/edit").hasAuthority("ROLE_ADMIN")
                .antMatchers(HttpMethod.POST, "/mobile/v1/auth/code", "/mobile/v1/auth/register", "/mobile/v1/auth/reset")
                .permitAll()
                .antMatchers("/loginCus/login")
                .permitAll()
                .antMatchers("/health/**", "/actuator/health", "/actuator/info")
                .permitAll()
                .antMatchers(HttpMethod.GET,
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**")
                .permitAll()
                .antMatchers(HttpMethod.POST, "/until/addCourse").hasAuthority("ROLE_ADMIN")
                .antMatchers(HttpMethod.PUT, "/until/updateCourse").hasAuthority("ROLE_ADMIN")
                .antMatchers(HttpMethod.DELETE, "/until/Course/Delete/**").hasAuthority("ROLE_ADMIN")
                .antMatchers(HttpMethod.GET,
                        "/until/**",
                        "/venue/getById",
                        "/venue/getByName",
                        "/venue/getAvailableVenues",
                        "/venue/getFid",
                        "/venue/getDate")
                .permitAll()
                .antMatchers("/static/**", "/**/*.jpg", "/**/*.JPG", "/**/*.png", "/**/*.mp4")
                .permitAll()
                .anyRequest().authenticated()
                .and()
                .addFilterBefore(jwtAuthenticationTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling()
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
                .and()
                .cors();
    }
}
