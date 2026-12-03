package kaasu_creator.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import kaasu_creator.dao.UserDao;
import kaasu_creator.model.User;

/**
 * Full-render smoke test: every authenticated page renders through Thymeleaf
 * (fragments included) without template errors. This is the guard that would
 * have caught the missing goal-detail template, and it protects the shared
 * navbar fragment on every page.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PageRenderingTest {

    private static final String EMAIL = "render@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserDao userDao;

    @BeforeEach
    void seedUser() {
        if (userDao.findByEmail(EMAIL).isEmpty()) {
            userDao.save(new User(null, "Render Tester", EMAIL, "hash", null));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/dashboard", "/income", "/budget", "/insights", "/goal", "/profile",
            "/timesheet", "/calculator", "/financial-calculator", "/ai-roadmap"})
    void authenticatedPage_rendersWithSharedNavbar(String path) throws Exception {
        mockMvc.perform(get(path).with(user(EMAIL)))
                .andExpect(status().isOk())
                // Rendered output must contain the fragment's navbar brand,
                // proving th:replace resolved rather than silently failing.
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Kaasu Creator")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/goal\"")));
    }
}
