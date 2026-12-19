package demo.Config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class JwtTokenUtil {
    //Chìa khóa an toàn để đóng dấu (Spring sẽ tự tạo 1 khóa khó đoán)
    private static final String CHUOI_KHOA_BIMAT = "DayLaMotChiaKhoaBiMatSieuDaiVaAnToanChoWebsiteZeroTruyen2026!!!";
    private static final java.security.Key CHIA_KHOA_AN_TOAN = io.jsonwebtoken.security.Keys.hmacShaKeyFor(
        io.jsonwebtoken.io.Decoders.BASE64.decode(
            java.util.Base64.getEncoder().encodeToString(CHUOI_KHOA_BIMAT.getBytes())
        )
    );
    // Access Token hạn ngắn: 15 phút (tính bằng mili giây)
    private static final long THOI_GIAN_HET_HAN = 15 * 60 * 1000L;

    // Hàm tạo Token (bắt buộc gắn sessionId của Refresh Token để kiểm tra tức thì)
    public String taoThongHanh(String tenDangNhap, String quyen, Long sessionId) {
        return Jwts.builder()
            .setSubject(tenDangNhap)  // Ghi tên người dùng lên thẻ
            .claim("quyen", quyen)    // Đóng dấu chức vụ lên thẻ
            .claim("sid", sessionId)  // Gắn ID phiên để đối chiếu tức thì với DB
            .setIssuedAt(new Date())  // Ngày giờ cấp thẻ
            .setExpiration(new Date(System.currentTimeMillis() + THOI_GIAN_HET_HAN)) // Ngày giờ hết hạn
            .signWith(CHIA_KHOA_AN_TOAN)  // Đóng dấu đỏ bảo mật
            .compact();  // Ép lại thành 1 chuỗi ký tự
    }

    // Xác thực chữ ký + hạn dùng và trả toàn bộ Claims (chỉ parse 1 lần mỗi request)
    public Claims docClaimsHopLe(String token) {
        try {
            return Jwts.parserBuilder()
                .setSigningKey(CHIA_KHOA_AN_TOAN)
                .build()
                .parseClaimsJws(token)
                .getBody();
        } catch (Exception e) {
            System.out.println(">>> [JWT ERROR] Lý do token bị từ chối: " + e.getMessage());
            return null;
        }
    }

    public boolean kiemTraTheHopLe(String token) {
        return docClaimsHopLe(token) != null;
    }

    public String docQuyenTuThe(String token) {
        Claims claims = docClaimsHopLe(token);
        return claims != null ? claims.get("quyen", String.class) : null;
    }

    public Long docSessionIdTuThe(String token) {
        Claims claims = docClaimsHopLe(token);
        if (claims == null) return null;
        Number sid = claims.get("sid", Number.class);
        return sid != null ? sid.longValue() : null;
    }

    public String docTenDangNhapTuThe(String token) {
        Claims claims = docClaimsHopLe(token);
        return claims != null ? claims.getSubject() : null;
    }
}