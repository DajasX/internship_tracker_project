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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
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

    @Test
    void addsApplication() throws Exception {
        mvc.perform(get("/applications/new")).andExpect(status().isOk());
        mvc.perform(post("/applications").param("company", "Google").param("position", "SWE Intern")
                .param("url", "").param("notes", "Referral").param("appliedDate", "2026-11-25"))
                .andExpect(status().is3xxRedirection());

        Application a = tracker.all().get(0);
        assertEquals("Google", a.getCompany());
        assertEquals("SWE Intern", a.getPosition());
        assertNull(a.getUrl());
        assertEquals("Referral", a.getNotes());
        assertEquals(LocalDate.of(2026, 11, 25), a.getAppliedDate());
    }

    @Test
    void invalidFormShowsErrorAndKeepsInput() throws Exception {
        mvc.perform(post("/applications").param("company", " ").param("position", "SWE Intern"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Company name is required")))
                .andExpect(content().string(containsString("value=\"SWE Intern\"")));
        mvc.perform(post("/applications").param("company", "Google").param("position", "SWE")
                .param("appliedDate", "2026-02-31"))
                .andExpect(content().string(containsString("Invalid application date")));

        assertTrue(tracker.all().isEmpty());
    }

    @Test
    void editsApplication() throws Exception {
        long id = tracker.add("Gogle", "SWE", "https://example.com", "Old", LocalDate.of(2026, 11, 25)).getId();

        mvc.perform(get("/applications/" + id)).andExpect(content().string(containsString("value=\"2026-11-25\"")));
        mvc.perform(post("/applications/" + id).param("company", "Google").param("position", "SWE")
                .param("url", "https://example.com").param("notes", "").param("appliedDate", "2026-11-26"))
                .andExpect(redirectedUrl("/applications/" + id + "?saved"));

        Application a = tracker.get(id);
        assertEquals("Google", a.getCompany());
        assertEquals("https://example.com", a.getUrl());
        assertNull(a.getNotes());
        assertEquals(LocalDate.of(2026, 11, 26), a.getAppliedDate());
    }

    @Test
    void invalidEditShowsErrorAndChangesNothing() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        mvc.perform(post("/applications/" + id).param("company", "Changed").param("position", ""))
                .andExpect(content().string(containsString("Position is required")))
                .andExpect(content().string(containsString("value=\"Changed\"")));

        assertEquals("Google", tracker.get(id).getCompany());
    }

    @Test
    void changesStatusAndShowsHistory() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        mvc.perform(post("/applications/" + id + "/status").param("status", "INTERVIEW").param("comment", "Call on Monday"))
                .andExpect(redirectedUrl("/applications/" + id + "?saved"));

        assertEquals(Status.INTERVIEW, tracker.get(id).getStatus());
        mvc.perform(get("/applications/" + id)).andExpect(content().string(containsString("Call on Monday")));
    }

    @Test
    void missingApplicationIsNotFound() throws Exception {
        mvc.perform(get("/applications/999")).andExpect(status().isNotFound())
                .andExpect(content().string(containsString("All applications")));
        mvc.perform(post("/applications/999/status").param("status", "OFFER")).andExpect(status().isNotFound());
    }

    @Test
    void otherWebsitesCantSendForms() throws Exception {
        mvc.perform(post("/applications").header("Sec-Fetch-Site", "cross-site")
                .param("company", "Spam").param("position", "Spam")).andExpect(status().isForbidden());
        mvc.perform(get("http://evil.example/")).andExpect(status().isForbidden());
        assertTrue(tracker.all().isEmpty());

        mvc.perform(post("/applications").header("Sec-Fetch-Site", "same-origin")
                .param("company", "Google").param("position", "SWE")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/").header("Sec-Fetch-Site", "cross-site")).andExpect(status().isOk());
    }
}
