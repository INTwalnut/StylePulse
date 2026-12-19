package com.stylepulse.start;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:workbench;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
class WorkbenchTest {
    @Autowired MockMvc mvc;
    @Autowired StringRedisTemplate redis;

    @Test
    void overviewIncludesStylesRulesAndSlots() throws Exception {
        boolean connected;
        try (var connection = redis.getConnectionFactory().getConnection()) {
            connected = "PONG".equals(connection.ping());
        } catch (RuntimeException ex) {
            connected = false;
        }
        assumeTrue(connected, "Redis unavailable");
        mvc.perform(get("/api/workbench")).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("0"))
                .andExpect(jsonPath("$.data.styles.length()").value(3))
                .andExpect(jsonPath("$.data.slots.length()").value(6))
                .andExpect(jsonPath("$.data.rules.length()").value(3));
    }

    @Test
    void comparisonUsesTenPercentThreshold() throws Exception {
        mvc.perform(get("/api/workbench/compare?liveQty=100&shadowQty=90"))
                .andExpect(jsonPath("$.data.diffQty").value(-10))
                .andExpect(jsonPath("$.data.review").value(true));
        mvc.perform(get("/api/workbench/compare?liveQty=0&shadowQty=0"))
                .andExpect(jsonPath("$.data.review").value(false));
        mvc.perform(get("/api/workbench/compare?liveQty=-1&shadowQty=0"))
                .andExpect(jsonPath("$.code").value("PARAM_ERROR"));
    }

    @Test
    void stockRequiresAllSizesAndFreshVersion() throws Exception {
        String request = """
                {"styleId":1,"version":0,"stocks":{"11":2,"12":30,"13":25,"14":40}}
                """;
        update("stock", request.replace("11", "19"), "SKU_MISMATCH");
        update("stock", request, "0");
        update("stock", request, "VERSION_CONFLICT");
    }

    @Test
    void staleRuleEditIsRejected() throws Exception {
        String request = """
                {"id":2,"version":3,"priority":10,"enabled":false,"cycle":1.2,"growth":1,"moq":100,"cap":3}
                """;
        update("rules", request, "0");
        update("rules", request, "VERSION_CONFLICT");
    }

    private void update(String resource, String body, String code) throws Exception {
        mvc.perform(put("/api/workbench/" + resource).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(code));
    }
}
