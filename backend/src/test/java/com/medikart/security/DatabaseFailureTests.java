package com.medikart.security;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** The account cannot be read while a token is checked: 500, never a 401 or 403. */
class DatabaseFailureTests extends FirebaseApiTest {

    @MockitoBean
    private UserRepository repository;

    @Test
    void anUnreachableDatabaseIsA500InTheSingleFormat() throws Exception {
        when(repository.findByFirebaseUid(anyString()))
                .thenThrow(new DataAccessResourceFailureException("down: secret-host:27017"));

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", bearer(token("uid-1").build())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }
}
