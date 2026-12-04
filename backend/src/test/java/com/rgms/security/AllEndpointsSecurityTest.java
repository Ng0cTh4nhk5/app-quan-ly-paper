package com.rgms.security;

import com.rgms.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Cổng Stage 0 (bảo mật): quét MỌI endpoint /api/v1 đang đăng ký trong Spring thay vì kiểm từng cái —
 * endpoint mới thêm mà quên bảo vệ sẽ làm test này đỏ.
 */
@DisplayName("Bảo mật — mọi endpoint /api/v1")
class AllEndpointsSecurityTest extends IntegrationTestBase {

    /** Endpoint công khai có chủ đích. */
    private static final Set<String> PUBLIC = Set.of("POST /api/v1/auth/login");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;

    record Endpoint(String method, String pattern, HandlerMethod handler) {
        String key() {
            return method + " " + pattern;
        }
    }

    private List<Endpoint> endpoints() {
        List<Endpoint> result = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mapping.getHandlerMethods().entrySet()) {
            for (String pattern : e.getKey().getPatternValues()) {
                if (!pattern.startsWith("/api/v1/")) continue;
                e.getKey().getMethodsCondition().getMethods()
                        .forEach(m -> result.add(new Endpoint(m.name(), pattern, e.getValue())));
            }
        }
        return result;
    }

    @Test
    @DisplayName("Quét được đủ endpoint (tránh test xanh vì không quét gì)")
    void quetDuEndpoint() {
        assertThat(endpoints()).hasSizeGreaterThan(60);
    }

    @Test
    @DisplayName("Không có token → 401 ở mọi endpoint (trừ đăng nhập)")
    void khongTokenLa401() throws Exception {
        List<String> leaks = new ArrayList<>();
        for (Endpoint ep : endpoints()) {
            if (PUBLIC.contains(ep.key())) continue;
            String url = ep.pattern().replaceAll("\\{[^}]+}", "1");
            int status = mockMvc.perform(request(HttpMethod.valueOf(ep.method()), url))
                    .andReturn().getResponse().getStatus();
            if (status != 401) leaks.add(ep.key() + " → " + status);
        }
        assertThat(leaks).as("endpoint trả về khác 401 khi không đăng nhập").isEmpty();
    }

    @Test
    @DisplayName("Mọi handler đều khai báo @PreAuthorize (ở method hoặc class), trừ đăng nhập")
    void moiHandlerCoPreAuthorize() {
        List<String> missing = new ArrayList<>();
        for (Endpoint ep : endpoints()) {
            if (PUBLIC.contains(ep.key())) continue;
            HandlerMethod h = ep.handler();
            boolean ok = AnnotatedElementUtils.hasAnnotation(h.getMethod(), PreAuthorize.class)
                    || AnnotatedElementUtils.hasAnnotation(h.getBeanType(), PreAuthorize.class);
            if (!ok) missing.add(ep.key() + " (" + h.getBeanType().getSimpleName() + "." + h.getMethod().getName() + ")");
        }
        assertThat(missing).as("handler thiếu @PreAuthorize").isEmpty();
    }
}
