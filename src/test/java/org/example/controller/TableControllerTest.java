package org.example.controller;

import org.example.config.CorsConfig;
import org.example.config.SecurityConfig;
import org.example.dto.request.TableCreationRequest;
import org.example.exception.ResourceNotFoundException;
import org.example.service.SchemaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({TableController.class, HealthController.class})
@Import({SecurityConfig.class, CorsConfig.class})
class TableControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SchemaService schemaService;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void tablesRequireAToken() throws Exception {
        mvc.perform(get("/api/tables")).andExpect(status().isUnauthorized());
    }

    @Test
    void listsTablesWithAToken() throws Exception {
        when(schemaService.listTables()).thenReturn(List.of());

        mvc.perform(get("/api/tables").with(jwt())).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }

    @Test
    void createsATable() throws Exception {
        String body = """
                {"tableName":"books","columns":[{"name":"id","fieldType":"BIGSERIAL","type":"BIGSERIAL","primaryKey":true}]}
                """;

        mvc.perform(post("/api/tables").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Table 'books' created successfully in PostgreSQL"));
        verify(schemaService).createTable(any(TableCreationRequest.class));
    }

    @Test
    void invalidRequestIsRejectedBeforeTheService() throws Exception {
        String body = """
                {"tableName":"Bad Name","columns":[]}
                """;

        mvc.perform(post("/api/tables").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("At least one column is required")))
                .andExpect(jsonPath("$.message", containsString("Invalid identifier")));
        verify(schemaService, never()).createTable(any());
    }

    @Test
    void malformedJsonIsABadRequest() throws Exception {
        mvc.perform(post("/api/tables").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid or malformed JSON request body"));
    }

    @Test
    void missingTableIsNotFound() throws Exception {
        when(schemaService.getTable("ghost")).thenThrow(new ResourceNotFoundException("Table not found: ghost"));

        mvc.perform(get("/api/tables/ghost").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Table not found: ghost"));
    }
}
