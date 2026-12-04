package com.rgms.security;

import com.rgms.support.IntegrationTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bảo mật & phân quyền đi qua HTTP + JWT thật (sổ vấn đề B1–B5, B8).
 */
@DisplayName("Bảo mật: đăng nhập, RBAC, phạm vi xem đề tài, tải file")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SecurityIntegrationTest extends IntegrationTestBase {

    private static final byte[] PDF_BYTES = "%PDF-1.4\n%test\n".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    JdbcTemplate jdbc;

    long topicOfGvA;
    long fileOfGvA;

    @BeforeAll
    void createTopicWithFile() throws Exception {
        Long kyId = jdbc.queryForObject("SELECT id FROM ky_nckh WHERE trang_thai = 'DANG_MO'", Long.class);
        Long ctId = jdbc.queryForObject("SELECT id FROM research_programs WHERE status = 'ACTIVE' ORDER BY id LIMIT 1", Long.class);
        var created = mockMvc.perform(post("/api/v1/de-tai")
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_a"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "tenDeTai", "Đề tài kiểm thử bảo mật", "linhVuc", "CNTT", "moTa", "test",
                                "kyNckhId", kyId, "chuongTrinhId", ctId))))
                .andExpect(status().isCreated())
                .andReturn();
        topicOfGvA = json(created).get("id").asLong();

        var uploaded = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(new MockMultipartFile("file", "thuyet-minh.pdf", "application/pdf", PDF_BYTES))
                        .param("deTaiId", String.valueOf(topicOfGvA))
                        .param("loai", "THUYET_MINH")
                        .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                .andExpect(status().isCreated())
                .andReturn();
        fileOfGvA = json(uploaded).get("id").asLong();
    }

    @Nested
    @DisplayName("Đăng nhập (B1)")
    class Login {

        @Test
        @DisplayName("Đúng mật khẩu → 200 + token + vai trò")
        void ok() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"nckh_b\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").isNotEmpty())
                    .andExpect(jsonPath("$.role").value("NCKH"));
        }

        @Test
        @DisplayName("Token mang họ tên (base64url, UTF-8) để giao diện chào đúng tên")
        void tokenCoHoTen() throws Exception {
            var res = json(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"nckh_b\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn());
            String hoTen = jdbc.queryForObject("SELECT ho_ten FROM nguoi_dung WHERE username = 'nckh_b'", String.class);
            String payload = new String(java.util.Base64.getUrlDecoder()
                    .decode(res.get("token").asText().split("\\.")[1]), StandardCharsets.UTF_8);
            org.assertj.core.api.Assertions.assertThat(hoTen).isNotBlank();
            org.assertj.core.api.Assertions.assertThat(objectMapper.readTree(payload).get("hoTen").asText())
                    .isEqualTo(hoTen);
        }

        @Test
        @DisplayName("Đăng nhập bằng email → 200")
        void byEmail() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"nckh_b@test.com\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Sai mật khẩu (kể cả admin) → 401")
        void wrongPassword() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"admin\",\"password\":\"password\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Không có mật khẩu → 400; user không tồn tại → 401 cùng thông báo")
        void missingOrUnknown() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"admin\"}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"khong_ton_tai\",\"password\":\"x\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Tên đăng nhập hoặc mật khẩu không đúng."));
        }

        @Test
        @DisplayName("Tài khoản bị khoá → 403")
        void locked() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"gv_khoa\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Token còn hạn nhưng tài khoản vừa bị khoá → 401")
        void tokenOfLockedUserRejected() throws Exception {
            String token = json(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"lanhdao\",\"password\":\"" + PASSWORD + "\"}"))
                    .andReturn()).get("token").asText();
            jdbc.update("UPDATE nguoi_dung SET trang_thai = 'DA_KHOA' WHERE username = 'lanhdao'");
            try {
                mockMvc.perform(get("/api/v1/de-tai").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                        .andExpect(status().isUnauthorized());
            } finally {
                jdbc.update("UPDATE nguoi_dung SET trang_thai = 'HOAT_DONG' WHERE username = 'lanhdao'");
            }
        }

        @Test
        @DisplayName("Không gửi token → 401")
        void noToken() throws Exception {
            mockMvc.perform(get("/api/v1/de-tai")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("RBAC trên các controller trước đây không có @PreAuthorize (B3)")
    class Rbac {

        @Test
        void gvKhongDuyetTamUng() throws Exception {
            mockMvc.perform(patch("/api/v1/advances/1/review").header(HttpHeaders.AUTHORIZATION, bearer("gv_a"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVED\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void keToanKhongRutDeTai() throws Exception {
            mockMvc.perform(post("/api/v1/topics/" + topicOfGvA + "/withdraw").header(HttpHeaders.AUTHORIZATION, bearer("ketoan"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void gvKhongXemHangDoiRut() throws Exception {
            mockMvc.perform(get("/api/v1/withdraw-requests").header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isForbidden());
        }

        @Test
        void pbKhongGiaHanHangLoat() throws Exception {
            mockMvc.perform(post("/api/v1/extensions/bulk").header(HttpHeaders.AUTHORIZATION, bearer("pb_c"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"additionalDays\":10,\"reason\":\"x\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void gvKhongXacNhanDuDieuKienNghiemThu() throws Exception {
            mockMvc.perform(patch("/api/v1/topics/" + topicOfGvA + "/confirm-eligible").header(HttpHeaders.AUTHORIZATION, bearer("gv_a"))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CONFIRM_ELIGIBLE\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void lanhDaoChiDoc() throws Exception {
            // Body hợp lệ: Spring kiểm @Valid trước khi tới @PreAuthorize.
            mockMvc.perform(post("/api/v1/de-tai").header(HttpHeaders.AUTHORIZATION, bearer("lanhdao"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "tenDeTai", "x", "linhVuc", "CNTT", "kyNckhId", 1, "chuongTrinhId", 1))))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Phạm vi xem đề tài (B5)")
    class Scope {

        @Test
        @DisplayName("GV khác không xem được chi tiết / danh sách gia hạn của đề tài người khác")
        void otherGv() throws Exception {
            mockMvc.perform(get("/api/v1/de-tai/" + topicOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/topics/" + topicOfGvA + "/extensions").header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/de-tai").header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", everyItem(not((int) topicOfGvA))));
        }

        @Test
        @DisplayName("PB chưa được phân công: không thấy đề tài trong danh sách, chi tiết 403")
        void reviewerNotAssigned() throws Exception {
            // DB dùng chung giữa các class test — chỉ kiểm đề tài KHÔNG được giao không lọt vào danh sách.
            mockMvc.perform(get("/api/v1/de-tai").header(HttpHeaders.AUTHORIZATION, bearer("pb_c")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", everyItem(not((int) topicOfGvA))));
            mockMvc.perform(get("/api/v1/de-tai/" + topicOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("pb_c")))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Kế toán không xem đề tài chưa ký hợp đồng")
        void accountantBeforeContract() throws Exception {
            mockMvc.perform(get("/api/v1/de-tai/" + topicOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("ketoan")))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Chủ nhiệm và NCKH xem được")
        void ownerAndNckh() throws Exception {
            mockMvc.perform(get("/api/v1/de-tai/" + topicOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/de-tai/" + topicOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("nckh_b")))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Tải lên / tải xuống file (B4, B8)")
    class Files {

        @Test
        @DisplayName("Người không có quyền xem đề tài không tải được file (403); chủ nhiệm tải được")
        void download() throws Exception {
            mockMvc.perform(get("/api/v1/files/download/" + fileOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/files/download/" + fileOfGvA).header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("File đuôi .pdf nhưng nội dung không phải PDF → 400")
        void fakePdf() throws Exception {
            mockMvc.perform(multipart("/api/v1/files/upload")
                            .file(new MockMultipartFile("file", "gia.pdf", "application/pdf", "MZ-not-a-pdf".getBytes()))
                            .param("deTaiId", String.valueOf(topicOfGvA)).param("loai", "THUYET_MINH")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Đuôi .doc không nằm trong whitelist → 400")
        void docNotAllowed() throws Exception {
            mockMvc.perform(multipart("/api/v1/files/upload")
                            .file(new MockMultipartFile("file", "cu.doc", "application/msword", PDF_BYTES))
                            .param("deTaiId", String.valueOf(topicOfGvA)).param("loai", "THUYET_MINH")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_a")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GV khác không upload vào đề tài người khác → 403")
        void uploadOtherTopic() throws Exception {
            mockMvc.perform(multipart("/api/v1/files/upload")
                            .file(new MockMultipartFile("file", "x.pdf", "application/pdf", PDF_BYTES))
                            .param("deTaiId", String.valueOf(topicOfGvA)).param("loai", "THUYET_MINH")
                            .header(HttpHeaders.AUTHORIZATION, bearer("gv_e")))
                    .andExpect(status().isForbidden());
        }
    }
}
