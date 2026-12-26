package com.switchos;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.support.TestInfrastructure;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestInfrastructure.class)
@TestPropertySource(properties = {"springdoc.api-docs.enabled=true"})
class OpenApiSpecTest {

    @Autowired
    MockMvc mvc;

    @Test
    void writesOpenApiSpecForTheWebClient() throws Exception {
        String spec = mvc.perform(MockMvcRequestBuilders.get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        assertThat(spec).contains("/api/v1/auth/email-code").contains("/api/v1/me");
        Path out = Path.of("target", "openapi.json");
        Files.createDirectories(out.getParent());
        Files.writeString(out, spec);
    }
}
