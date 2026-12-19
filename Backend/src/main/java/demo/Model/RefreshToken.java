package demo.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "refresh_token")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Lưu bản chia nhỏ SHA-256 (64 ký tự hex), không lưu raw token(token gốc) trực tiếp
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    // Mỗi tài khoản có thể có nhiều Refresh Token (nhiều thiết bị)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tai_khoan_id", nullable = false)
    private TaiKhoan taiKhoan;

    @Builder.Default
    @Column(nullable = false)
    private LocalDateTime ngayTao = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime ngayHetHan;

    @Builder.Default
    @Column(nullable = false)
    private boolean daThuHoi = false;

    // Lý do thu hồi: ROTATED, LOGOUT, PASSWORD_CHANGED, EXPIRED, REUSE_DETECTED, ADMIN_REVOKE
    @Column(length = 32)
    private String lyDoThuHoi;
}