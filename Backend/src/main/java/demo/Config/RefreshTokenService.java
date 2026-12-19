package demo.Config;

import demo.Model.RefreshToken;
import demo.Model.TaiKhoan;
import demo.Repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class RefreshTokenService {

    private static final int SO_NGAY_HET_HAN = 7;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    // Sinh chuỗi ngẫu nhiên 256-bit dạng Base64URL
    private String sinhTokenNgauNhien() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // Chia SHA-256 trước khi lưu hoặc tra cứu trong Data base
    private String bamSha256(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Không tìm thấy thuật toán SHA-256", e);
        }
    }

    // Tạo đồng thời Refresh Token (lưu DB) và Access Token (JWT có gắn sid để kiểm tra tức thì)
    @Transactional
    public Map<String, String> taoCapToken(TaiKhoan taiKhoan) {
        String rawRefreshToken = sinhTokenNgauNhien();
        RefreshToken banGhi = RefreshToken.builder()
                .tokenHash(bamSha256(rawRefreshToken))
                .taiKhoan(taiKhoan)
                .ngayTao(LocalDateTime.now())
                .ngayHetHan(LocalDateTime.now().plusDays(SO_NGAY_HET_HAN))
                .daThuHoi(false)
                .build();
        RefreshToken daLuu = refreshTokenRepository.save(banGhi);

        String accessToken = jwtTokenUtil.taoThongHanh(
                taiKhoan.getTenDangNhap(),
                taiKhoan.getQuyen(),
                daLuu.getId()
        );

        Map<String, String> capToken = new LinkedHashMap<>();
        capToken.put("accessToken", accessToken);
        capToken.put("refreshToken", rawRefreshToken);
        return capToken;
    }

    // Kiểm tra tức thì trạng thái phiên và lấy TaiKhoan mới nhất từ DB cho JwtFilter
    @Transactional(readOnly = true)
    public Optional<TaiKhoan> kiemTraPhienConHieuLuc(Long sessionId) {
        if (sessionId == null) return Optional.empty();
        return refreshTokenRepository.findByIdWithTaiKhoan(sessionId)
                .filter(rt -> !rt.isDaThuHoi())
                .filter(rt -> !rt.getNgayHetHan().isBefore(LocalDateTime.now()))
                .map(RefreshToken::getTaiKhoan);
    }

    // Làm mới Access Token + xoay vòng Refresh Token
    @Transactional
    public Map<String, Object> lamMoiToken(String rawRefreshToken) {
        Map<String, Object> ketQua = new LinkedHashMap<>();

        if (rawRefreshToken == null || rawRefreshToken.trim().isEmpty()) {
            ketQua.put("status", 401);
            ketQua.put("thongBao", "Thiếu Refresh Token!");
            return ketQua;
        }

        Optional<RefreshToken> opt = refreshTokenRepository.findByTokenHash(bamSha256(rawRefreshToken.trim()));
        if (opt.isEmpty()) {
            ketQua.put("status", 401);
            ketQua.put("thongBao", "Refresh Token không hợp lệ!");
            return ketQua;
        }

        RefreshToken tokenCu = opt.get();
        TaiKhoan taiKhoan = tokenCu.getTaiKhoan();

        // Reuse Detection: chỉ thu hồi toàn bộ phiên nếu token bị dùng lại từng bị xoay vòng (ROTATED)
        if (tokenCu.isDaThuHoi()) {
            if ("ROTATED".equals(tokenCu.getLyDoThuHoi())) {
                refreshTokenRepository.thuHoiTatCaCuaTaiKhoan(taiKhoan, "REUSE_DETECTED");
            }
            ketQua.put("status", 401);
            ketQua.put("thongBao", "Phiên đăng nhập đã bị thu hồi! Vui lòng đăng nhập lại.");
            return ketQua;
        }

        if (tokenCu.getNgayHetHan().isBefore(LocalDateTime.now())) {
            tokenCu.setDaThuHoi(true);
            tokenCu.setLyDoThuHoi("EXPIRED");
            refreshTokenRepository.save(tokenCu);
            ketQua.put("status", 401);
            ketQua.put("thongBao", "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại!");
            return ketQua;
        }

        // Đánh dấu token cũ đã thu hồi rồi cấp cặp token mới (có sid mới)
        tokenCu.setDaThuHoi(true);
        tokenCu.setLyDoThuHoi("ROTATED");
        refreshTokenRepository.save(tokenCu);

        Map<String, String> capTokenMoi = taoCapToken(taiKhoan);

        ketQua.put("status", 200);
        ketQua.put("accessToken", capTokenMoi.get("accessToken"));
        ketQua.put("refreshToken", capTokenMoi.get("refreshToken"));
        ketQua.put("tenUser", taiKhoan.getNguoiDung() != null ? taiKhoan.getNguoiDung().getTenTaiKhoan() : taiKhoan.getTenDangNhap());
        ketQua.put("quyen", taiKhoan.getQuyen());
        return ketQua;
    }

    // Thu hồi 1 token khi bấm Đăng xuất trên 1 thiết bị (không ghi đè nếu đã bị ROTATED)
    @Transactional
    public void thuHoiRefreshToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.trim().isEmpty()) return;
        refreshTokenRepository.findByTokenHash(bamSha256(rawRefreshToken.trim()))
                .filter(rt -> !rt.isDaThuHoi())
                .ifPresent(rt -> {
                    rt.setDaThuHoi(true);
                    rt.setLyDoThuHoi("LOGOUT");
                    refreshTokenRepository.save(rt);
                });
    }

    // Thu hồi toàn bộ token của tài khoản (gọi khi đổi mật khẩu)
    @Transactional
    public void thuHoiTatCaCuaTaiKhoan(TaiKhoan taiKhoan) {
        thuHoiTatCaCuaTaiKhoan(taiKhoan, "PASSWORD_CHANGED");
    }

    @Transactional
    public void thuHoiTatCaCuaTaiKhoan(TaiKhoan taiKhoan, String lyDo) {
        if (taiKhoan == null) return;
        refreshTokenRepository.thuHoiTatCaCuaTaiKhoan(taiKhoan, lyDo);
    }

    // Gọi thủ công hoặc gắn @Scheduled nếu muốn dọn rác định kỳ
    @Transactional
    public int donDepTokenCu() {
        return refreshTokenRepository.donDepTokenCu(LocalDateTime.now());
    }
}