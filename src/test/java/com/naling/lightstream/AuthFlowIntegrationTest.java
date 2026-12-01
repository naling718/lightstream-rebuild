package com.naling.lightstream;

import com.naling.lightstream.user.User;
import com.naling.lightstream.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setup(){
        userRepository.deleteAll();
    }

    @Test
    void registerStoresBcryptHashAndRejectsDuplicate() throws Exception{
        String body = "{\"email\":\"alice@example.com\",\"password\":\"password123\"}";
        // The first time register
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        // Assert the first register
        // orElseThrow(), if a user is there, unwrap it and give back the plain User.
        User user = userRepository.findByEmail("alice@example.com").orElseThrow();
        assertNotEquals("password", user.getPasswordHash());
        assertTrue(user.getPasswordHash().startsWith("$2a$"));
        assertTrue(passwordEncoder.matches("password123", user.getPasswordHash()));

        // The second time reject
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }


}
