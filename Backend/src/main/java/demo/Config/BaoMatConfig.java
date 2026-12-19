package demo.Config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

// THƯ VIỆN ĐỂ LÀM TÍNH NĂNG CORS
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.cors.CorsConfigurationSource;
import java.util.Arrays;

@Configuration
@EnableMethodSecurity
public class BaoMatConfig {

    @Autowired
    private JwtFilter jwtFilter;
    
    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    // Tắt tự động đăng ký JwtFilter ở tầng Servlet (chỉ chạy đúng 1 lần trong SecurityFilterChain)
    @Bean
    public FilterRegistrationBean<JwtFilter> jwtFilterRegistration(JwtFilter filter) {
        FilterRegistrationBean<JwtFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
    
    // CẤU HÌNH TRẠM KIỂM TRA (CORS)
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        
        // 1. Cho phép tất cả các tên miền (Frontend) được gọi vào API của bạn
        configuration.setAllowedOriginPatterns(Arrays.asList("*")); 
        
        // 2. Cho phép tất cả các hành động (GET, POST, PUT, DELETE, OPTIONS)
        configuration.setAllowedMethods(Arrays.asList("*"));
        
        // 3. Cho phép gửi tất cả các loại Header (để gửi được thẻ Bearer Token)
        configuration.setAllowedHeaders(Arrays.asList("*"));
        
        // 4. Khai báo nguồn áp dụng cấu hình
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration); // Áp dụng cho mọi API (/**)
        return source;
    }
    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        
        // Bật cấu hình CORS
        http.cors(cors -> cors.configurationSource(corsConfigurationSource()));

        http.csrf(csrf -> csrf.disable()) 
            // Không lưu Session trên server vì hệ thống dùng JWT
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Phân biệt rõ 401 (chưa đăng nhập / Access Token hết hạn) với 403 (không đủ quyền)
            .exceptionHandling(ex -> ex.authenticationEntryPoint((req, res, authEx) -> {
                res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                res.setContentType("application/json;charset=UTF-8");
                res.getWriter().write("{\"thongBao\":\"Access Token không hợp lệ hoặc đã hết hạn\"}");
            }))
            .authorizeHttpRequests(auth -> auth
            // Cho phép đường dẫn báo lỗi /error và preflight OPTIONS (tránh biến lỗi 500/400 thành 403)
            .requestMatchers("/error").permitAll()
            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

            // Cho phép thả tự do Đăng ký, Đăng nhập, Làm mới Token, Đăng xuất
            .requestMatchers(
                "/v1/nguoi-dung/dang-ky",
                "/v1/nguoi-dung/dang-nhap",
                "/v1/nguoi-dung/google-login",
                "/v1/nguoi-dung/refresh-token",
                "/v1/nguoi-dung/dang-xuat"
            ).permitAll()
            
            // Cho phép ai cũng được xem ảnh
            .requestMatchers("/uploads/**").permitAll() 
            
            // CHỈ CHO PHÉP XEM (GET) truyện và chương là không cần thẻ
            .requestMatchers(HttpMethod.GET, "/v1/truyen", "/v1/truyen/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/v1/chuong/**", "/v1/truyen/*/chuong").permitAll() 
            .requestMatchers(HttpMethod.GET, "/v1/the-loai", "/v1/the-loai/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/v1/tuong-tac/danh-gia/**").permitAll()
            .requestMatchers(HttpMethod.POST, "/v1/tuong-tac/tang-view/**").permitAll()
            
            // Khu vực bên trong: BẮT BUỘC PHẢI XUẤT TRÌNH THẺ
            .anyRequest().authenticated()
        )
        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        
        return http.build();
    }
}