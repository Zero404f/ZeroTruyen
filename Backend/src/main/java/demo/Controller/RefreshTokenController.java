package demo.Controller;

import demo.Config.RefreshTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/nguoi-dung")
public class RefreshTokenController {

    @Autowired
    private RefreshTokenService refreshTokenService;

    // Đổi Refresh Token lấy cặp Access Token + Refresh Token mới
    @PostMapping("/refresh-token")
    public ResponseEntity<?> lamMoiToken(@RequestBody(required = false) Map<String, String> body) {
        String rawRefreshToken = body != null ? body.get("refreshToken") : null;
        Map<String, Object> ketQua = refreshTokenService.lamMoiToken(rawRefreshToken);
        int status = (int) ketQua.remove("status");
        return ResponseEntity.status(status).body(ketQua);
    }

    // Đăng xuất: thu hồi Refresh Token ở phía server
    @PostMapping("/dang-xuat")
    public ResponseEntity<?> dangXuat(@RequestBody(required = false) Map<String, String> body) {
        String rawRefreshToken = body != null ? body.get("refreshToken") : null;
        refreshTokenService.thuHoiRefreshToken(rawRefreshToken);
        return ResponseEntity.ok(Map.of("thongBao", "Đăng xuất thành công!"));
    }
}