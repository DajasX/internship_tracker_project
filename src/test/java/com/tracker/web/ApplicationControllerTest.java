package com.tracker.web;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.service.TrackerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Starts the web application with a database in memory and checks the pages. */
@SpringBootTest(properties = "tracker.db=:memory:")
@AutoConfigureMockMvc
class ApplicationControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private TrackerService tracker;

    @BeforeEach
    void clearDatabase() {
        tracker.all().stream().map(Application::getId).toList().forEach(tracker::delete);
    }

    @Test
    void emptyList() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("No applications found.")));
    }

    @Test
    void showsApplication() throws Exception {
        tracker.add("Google", "SWE Intern", "https://example.com/job", "Referral", LocalDate.of(2026, 11, 25));

        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("SWE Intern")))
                .andExpect(content().string(containsString("href=\"https://example.com/job\"")))
                .andExpect(content().string(containsString("25.11.2026")))
                .andExpect(content().string(containsString("Referral")));
    }

    @Test
    void filtersByCompanyAndStatus() throws Exception {
        tracker.add("Google", "Java Intern", null, null, null);
        long rejected = tracker.add("Google", "QA Intern", null, null, null).getId();
        tracker.changeStatus(rejected, Status.REJECTED, null);
        tracker.add("Yandex", "Data Intern", null, null, null);

        mvc.perform(get("/").param("company", "goo").param("status", "REJECTED"))
                .andExpect(content().string(containsString("QA Intern")))
                .andExpect(content().string(not(containsString("Java Intern"))))
                .andExpect(content().string(not(containsString("Data Intern"))));
        // This is what the form sends when nothing is selected
        mvc.perform(get("/").param("company", "").param("status", "")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Data Intern")));
    }

    @Test
    void unknownStatusIsBadRequest() throws Exception {
        mvc.perform(get("/").param("status", "NOPE")).andExpect(status().isBadRequest());
    }

    @Test
    void userTextIsNotTreatedAsHtml() throws Exception {
        tracker.add("<script>alert(1)</script>", "Intern", "javascript:alert(2)", null, null);

        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>"))))
                .andExpect(content().string(not(containsString("javascript:"))));
    }
}
