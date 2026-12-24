package com.tracker.web;

import com.tracker.model.Application;
import com.tracker.model.Interview;
import com.tracker.model.InterviewType;
import com.tracker.model.Status;
import com.tracker.service.InterviewService;
import com.tracker.service.SkillService;
import com.tracker.service.TrackerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
    @Autowired
    private InterviewService interviews;
    @Autowired
    private SkillService skills;

    @BeforeEach
    void clearDatabase() {
        tracker.all().stream().map(Application::getId).toList().forEach(tracker::delete);
        skills.setMySkills("");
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
                .andExpect(content().string(not(containsString("href=\"javascript:"))));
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
    void newApplicationFindsSkillsInPosting() throws Exception {
        mvc.perform(get("/applications/new")).andExpect(content().string(containsString("name=\"posting\"")))
                .andExpect(content().string(not(containsString("name=\"requirements\""))));
        mvc.perform(post("/applications").param("company", "Google").param("position", "SWE")
                .param("posting", "We need Java, Git and Docker")).andExpect(status().is3xxRedirection());

        assertEquals("Java, Git, Docker", tracker.all().get(0).getRequirements());
    }

    @Test
    void newApplicationIsSavedEvenIfPostingHasNoSkills() throws Exception {
        String page = mvc.perform(post("/applications").param("company", "Google").param("position", "SWE")
                .param("posting", "Bring a towel")).andReturn().getResponse().getRedirectedUrl();

        assertEquals("/applications/" + tracker.all().get(0).getId() + "?saved&noSkills", page);
        mvc.perform(get("/applications/" + tracker.all().get(0).getId()).param("saved", "").param("noSkills", ""))
                .andExpect(content().string(containsString("known skills were found")));
    }

    @Test
    void invalidFormShowsErrorAndKeepsInput() throws Exception {
        mvc.perform(post("/applications").param("company", " ").param("position", "SWE Intern")
                .param("posting", "We need Java"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("We need Java")))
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
                .andExpect(content().string(containsString("This page can't be shown")));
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

    @Test
    void addsInterviewAndChangesStatus() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        mvc.perform(post("/applications/" + id + "/interviews").param("scheduledAt", "2100-01-15T14:30")
                .param("type", "TECHNICAL").param("link", "https://example.com/call").param("notes", "")
                .param("changeStatus", "true")).andExpect(redirectedUrl("/applications/" + id + "?saved"));

        Interview i = interviews.forApplication(id).get(0);
        assertEquals(LocalDateTime.of(2100, 1, 15, 14, 30), i.scheduledAt());
        assertEquals(InterviewType.TECHNICAL, i.type());
        assertEquals(Status.INTERVIEW, tracker.get(id).getStatus());
        for (String page : new String[]{"/interviews", "/applications/" + id}) {
            mvc.perform(get(page)).andExpect(status().isOk())
                    .andExpect(content().string(containsString("15.01.2100 14:30")))
                    .andExpect(content().string(containsString("href=\"https://example.com/call\"")));
        }
    }

    @Test
    void interviewDoesNotReopenClosedApplication() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        tracker.changeStatus(id, Status.REJECTED, null);

        mvc.perform(post("/applications/" + id + "/interviews").param("scheduledAt", "2026-01-15T14:30")
                .param("type", "HR").param("changeStatus", "true")).andExpect(status().is3xxRedirection());

        assertEquals(Status.REJECTED, tracker.get(id).getStatus());
    }

    @Test
    void invalidInterviewShowsErrorAndKeepsInput() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        mvc.perform(post("/applications/" + id + "/interviews").param("scheduledAt", "").param("type", "HR")
                .param("notes", "Bring laptop"))
                .andExpect(content().string(containsString("Date and time are required")))
                .andExpect(content().string(containsString("Bring laptop")));

        assertTrue(interviews.forApplication(id).isEmpty());
    }

    @Test
    void deletesOnlyInterviewsOfThisApplication() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        long other = tracker.add("Yandex", "SWE", null, null, null).getId();
        long interview = interviews.add(id, LocalDateTime.now(), InterviewType.HR, null, null).id();

        mvc.perform(post("/applications/" + other + "/interviews/" + interview + "/delete"))
                .andExpect(status().isNotFound());
        assertEquals(1, interviews.forApplication(id).size());

        mvc.perform(post("/applications/" + id + "/interviews/" + interview + "/delete"))
                .andExpect(status().is3xxRedirection());
        assertTrue(interviews.forApplication(id).isEmpty());
    }

    @Test
    void deletesApplication() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();

        mvc.perform(get("/applications/" + id + "/delete")).andExpect(status().isMethodNotAllowed());
        assertEquals(1, tracker.all().size(), "opening a link must not delete anything");

        mvc.perform(post("/applications/" + id + "/delete")).andExpect(redirectedUrl("/"));
        assertTrue(tracker.all().isEmpty());
        mvc.perform(post("/applications/" + id + "/delete")).andExpect(status().isNotFound());
    }

    @Test
    void exportsCsv() throws Exception {
        tracker.add("Zürich", "SWE", null, null, null);

        mvc.perform(get("/applications.csv")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("applications.csv")))
                .andExpect(content().string(containsString("Zürich")));
    }

    @Test
    void showsStatistics() throws Exception {
        mvc.perform(get("/statistics")).andExpect(status().isOk())
                .andExpect(content().string(containsString("No applications yet.")));

        long id = tracker.add("Google", "SWE", null, null, LocalDate.of(2026, 11, 25)).getId();
        mvc.perform(get("/statistics")).andExpect(status().isOk())
                .andExpect(content().string(containsString("no responses yet")));

        tracker.changeStatus(id, Status.OFFER, null);
        mvc.perform(get("/statistics")).andExpect(status().isOk())
                .andExpect(content().string(containsString("11.2026")))
                .andExpect(content().string(containsString("100%")));
    }

    @Test
    void showsSkillMatch() throws Exception {
        mvc.perform(post("/applications").param("company", "Google").param("position", "SWE")
                .param("requirements", "JavaScript, Docker")).andExpect(status().is3xxRedirection());
        long id = tracker.all().get(0).getId();
        mvc.perform(get("/applications/" + id)).andExpect(status().isOk())
                .andExpect(content().string(containsString("your skills")));

        mvc.perform(post("/skills").param("skills", "JS, SQL")).andExpect(redirectedUrl("/skills?saved"));

        mvc.perform(get("/skills")).andExpect(content().string(containsString("JS, SQL")));
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("50%")));
        mvc.perform(get("/applications/" + id)).andExpect(status().isOk())
                .andExpect(content().string(containsString("50% (1 of 2)")))
                .andExpect(content().string(containsString("<li>Docker</li>")));
    }

    @Test
    void editFormClearsRequirements() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        skills.setRequirements(id, "Java");

        mvc.perform(post("/applications/" + id).param("company", "Google").param("position", "SWE")
                .param("requirements", "")).andExpect(status().is3xxRedirection());

        assertNull(tracker.get(id).getRequirements());
    }

    @Test
    void statisticsShowMissingSkills() throws Exception {
        skills.setRequirements(tracker.add("Google", "SWE", null, null, null).getId(), "Java, Docker");
        mvc.perform(get("/statistics")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Nothing to show.")));

        skills.setMySkills("Java");
        mvc.perform(get("/statistics")).andExpect(status().isOk())
                .andExpect(content().string(containsString("<td>Docker</td>")))
                .andExpect(content().string(not(containsString("<td>Java</td>"))));
    }

    @Test
    void findsRequiredSkillsInPosting() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        skills.setRequirements(id, "Git");

        mvc.perform(post("/applications/" + id + "/posting").param("posting", "We need Java, Git and Docker"))
                .andExpect(redirectedUrl("/applications/" + id + "?saved"));

        assertEquals("Git, Java, Docker", tracker.get(id).getRequirements());
    }

    @Test
    void postingWithoutSkillsShowsErrorAndKeepsText() throws Exception {
        long id = tracker.add("Google", "SWE", null, null, null).getId();
        skills.setRequirements(id, "Git");

        mvc.perform(post("/applications/" + id + "/posting").param("posting", "Bring a towel"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No known skills found")))
                .andExpect(content().string(containsString("Bring a towel")));
        assertEquals("Git", tracker.get(id).getRequirements());
    }

    @Test
    void styleAddressChangesWithItsContent() throws Exception {
        String page = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();
        var link = Pattern.compile("/style-[0-9a-f]+\\.css").matcher(page);

        assertTrue(link.find(), "no hash in the address of style.css");
        mvc.perform(get(link.group())).andExpect(status().isOk());
    }

    @Test
    void chartCountsAllApplicationsEvenWhenFiltered() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(not(containsString("class=\"stages\""))));
        tracker.add("Google", "SWE", null, null, null);
        tracker.add("SAP", "SWE", null, null, null);
        tracker.changeStatus(tracker.add("BMW", "SWE", null, null, null).getId(), Status.REJECTED, null);

        mvc.perform(get("/").param("status", "REJECTED"))
                .andExpect(content().string(containsString("<span class=\"number\">2</span>")))
                .andExpect(content().string(containsString("--share: 0.5")))
                .andExpect(content().string(not(containsString("Google"))));
    }
}
