package demo.Repository;

import demo.Model.RefreshToken;
import demo.Model.TaiKhoan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // Lấy phiên kèm TaiKhoan trong 1 câu SQL để kiểm tra tức thì ở JwtFilter
    @Query("SELECT r FROM RefreshToken r JOIN FETCH r.taiKhoan WHERE r.id = :id")
    Optional<RefreshToken> findByIdWithTaiKhoan(@Param("id") Long id);

    // Thu hồi toàn bộ phiên của 1 tài khoản kèm lý do
    @Modifying
    @Query("UPDATE RefreshToken r SET r.daThuHoi = true, r.lyDoThuHoi = :lyDo WHERE r.taiKhoan = :taiKhoan AND r.daThuHoi = false")
    int thuHoiTatCaCuaTaiKhoan(@Param("taiKhoan") TaiKhoan taiKhoan, @Param("lyDo") String lyDo);

    // Xóa bớt token đã hết hạn hoặc đã thu hồi để gọn Data base
    @Modifying
    @Query("DELETE FROM RefreshToken r WHERE r.ngayHetHan < :bayGio OR r.daThuHoi = true")
    int donDepTokenCu(@Param("bayGio") LocalDateTime bayGio);
}