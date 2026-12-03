package com.rgms.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.rgms.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Giữ FE và BE khớp nhau: OpenAPI sinh từ code được chụp vào {@code frontend/tests/contract/openapi.json};
 * test FE ({@code store-contract.test.js}) đối chiếu mọi request của FE với file này.
 *
 * Đổi API mà quên cập nhật bản chụp → test này đỏ. Cập nhật bản chụp:
 * {@code mvn -B test -Dtest=OpenApiSnapshotTest -Dopenapi.update=true}, rồi chạy lại {@code npm test} ở frontend.
 */
@DisplayName("Contract — bản chụp OpenAPI cho test FE")
class OpenApiSnapshotTest extends IntegrationTestBase {

    private static final Path SNAPSHOT = Path.of("../frontend/tests/contract/openapi.json");

    @Test
    @DisplayName("OpenAPI sinh từ code trùng bản chụp FE đang dùng")
    void snapshotKhop() throws Exception {
        String body = mockMvc.perform(get("/api-docs")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        ObjectNode live = (ObjectNode) objectMapper.readTree(body);
        live.remove("servers");   // phụ thuộc host chạy test

        boolean update = Boolean.getBoolean("openapi.update");
        if (update || !Files.exists(SNAPSHOT)) {
            ObjectMapper sorted = objectMapper.copy()
                    .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                    .enable(SerializationFeature.INDENT_OUTPUT);
            Object asMap = objectMapper.treeToValue(live, Object.class);
            String json = sorted.writeValueAsString(asMap).replace("\r\n", "\n") + "\n";
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, json, StandardCharsets.UTF_8);
        }

        JsonNode saved = objectMapper.readTree(Files.readString(SNAPSHOT, StandardCharsets.UTF_8));
        assertThat(saved)
                .as("API đã đổi nhưng bản chụp %s chưa cập nhật — chạy lại với -Dopenapi.update=true", SNAPSHOT)
                .isEqualTo(live);
    }
}
