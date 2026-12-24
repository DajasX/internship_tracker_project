package com.tracker.web;

import com.tracker.model.Application;
import com.tracker.model.Interview;
import com.tracker.model.InterviewType;
import com.tracker.model.Status;
import com.tracker.service.CsvExporter;
import com.tracker.service.InterviewService;
import com.tracker.service.SkillService;
import com.tracker.service.TrackerService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/** Pages with applications. */
@Controller
public class ApplicationController {
    private final TrackerService tracker;
    private final InterviewService interviews;
    private final SkillService skills;
    private final CsvExporter exporter;

    public ApplicationController(TrackerService tracker, InterviewService interviews, SkillService skills,
                                 CsvExporter exporter) {
        this.tracker = tracker;
        this.interviews = interviews;
        this.skills = skills;
        this.exporter = exporter;
    }

    /**
     * List of applications.
     *
     * @param company part of the company name; empty means any
     * @param status  empty means any
     */
    @GetMapping("/")
    public String list(@RequestParam(defaultValue = "") String company,
                       @RequestParam(required = false) Status status, Model model) {
        List<Application> all = tracker.all();
        Map<Status, Integer> counts = new EnumMap<>(Status.class);
        for (Status s : Status.values()) {
            counts.put(s, 0);
        }
        all.forEach(a -> counts.merge(a.getStatus(), 1, Integer::sum));

        List<Application> applications = company.isBlank() ? all : tracker.searchByCompany(company);
        if (status != null) {
            applications = applications.stream().filter(a -> a.getStatus() == status).toList();
        }
        model.addAttribute("total", all.size());
        model.addAttribute("upcoming", interviews.upcoming(LocalDateTime.now()).stream().limit(2).toList());
        model.addAttribute("missingSkills", skills.missingSkills().stream().limit(4).toList());
        model.addAttribute("counts", counts);
        model.addAttribute("largest", Collections.max(counts.values())); // the tallest column of the chart
        model.addAttribute("applications", applications);
        model.addAttribute("matches", skills.matches(applications));
        model.addAttribute("statuses", Status.values());
        model.addAttribute("company", company);
        model.addAttribute("status", status);
        return "applications"; // templates/applications.html
    }

    /** Empty form for a new application. */
    @GetMapping("/applications/new")
    public String newApplication(Model model) {
        model.addAttribute("form", ApplicationForm.empty());
        return "new-application";
    }

    /**
     * Saves a new application and finds the required skills in the text of the posting, if there is one. After saving, the browser is redirected to another page,
     * so that refreshing it doesn't send the form again.
     */
    @PostMapping("/applications")
    public String add(ApplicationForm form, @RequestParam(defaultValue = "") String posting, Model model) {
        try {
            Application a = tracker.add(form.company(), form.position(), form.url(), form.notes(), form.date());
            skills.setRequirements(a.getId(), form.requirements());
            boolean found = posting.isBlank() || skills.addRequirementsFromPosting(a.getId(), posting);
            return "redirect:/applications/" + a.getId() + (found ? "?saved" : "?saved&noSkills");
        } catch (IllegalArgumentException e) {
            model.addAttribute("form", form);
            model.addAttribute("posting", posting);
            model.addAttribute("error", e.getMessage());
            return "new-application";
        }
    }

    /** One application: edit form, status and history. */
    @GetMapping("/applications/{id}")
    public String details(@PathVariable long id, Model model) {
        return detailsPage(tracker.get(id), model);
    }

    @PostMapping("/applications/{id}")
    public String update(@PathVariable long id, ApplicationForm form, Model model) {
        Application a = tracker.get(id);
        try {
            tracker.updateDetails(id, form.company(), form.position(), form.url(), form.notes(), form.date());
            skills.setRequirements(id, form.requirements());
            return "redirect:/applications/" + id + "?saved";
        } catch (IllegalArgumentException e) {
            model.addAttribute("form", form);
            model.addAttribute("error", e.getMessage());
            return detailsPage(a, model);
        }
    }

    /** Adds the skills found in the text of the posting to the required skills. */
    @PostMapping("/applications/{id}/posting")
    public String readPosting(@PathVariable long id, @RequestParam String posting, Model model) {
        if (skills.addRequirementsFromPosting(id, posting)) {
            return "redirect:/applications/" + id + "?saved";
        }
        model.addAttribute("posting", posting);
        model.addAttribute("postingError", "No known skills found in this text. You can add them in Edit details.");
        return detailsPage(tracker.get(id), model);
    }

    @PostMapping("/applications/{id}/status")
    public String changeStatus(@PathVariable long id, @RequestParam Status status,
                               @RequestParam(defaultValue = "") String comment) {
        tracker.changeStatus(id, status, comment);
        return "redirect:/applications/" + id + "?saved";
    }

    /** @param changeStatus also change the status to Interview, unless the process is already over */
    @PostMapping("/applications/{id}/interviews")
    public String addInterview(@PathVariable long id, InterviewForm form,
                               @RequestParam(defaultValue = "false") boolean changeStatus, Model model) {
        Application a = tracker.get(id);
        try {
            interviews.add(id, form.dateTime(), form.type(), form.link(), form.notes());
        } catch (IllegalArgumentException e) {
            model.addAttribute("interviewForm", form);
            model.addAttribute("interviewError", e.getMessage());
            return detailsPage(a, model);
        }
        if (changeStatus && !a.getStatus().isFinal()) {
            tracker.changeStatus(id, Status.INTERVIEW, null);
        }
        return "redirect:/applications/" + id + "?saved";
    }

    @PostMapping("/applications/{id}/interviews/{interviewId}/delete")
    public String deleteInterview(@PathVariable long id, @PathVariable long interviewId) {
        Interview interview = interviews.forApplication(id).stream()
                .filter(i -> i.id() == interviewId).findFirst().orElseThrow();
        interviews.delete(interview.id());
        return "redirect:/applications/" + id + "?saved";
    }

    @PostMapping("/applications/{id}/delete")
    public String delete(@PathVariable long id) {
        tracker.get(id); // not found if there is no such application
        tracker.delete(id);
        return "redirect:/";
    }

    /** All applications as a file; the browser downloads it instead of opening. */
    @GetMapping("/applications.csv")
    public ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"applications.csv\"")
                .body(exporter.toBytes(tracker.all()));
    }

    /** If a form couldn't be saved, it is already in the model with what the user typed. */
    private String detailsPage(Application a, Model model) {
        model.addAttribute("app", a); // the name "application" is reserved in Thymeleaf
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", ApplicationForm.of(a));
        }
        if (!model.containsAttribute("interviewForm")) {
            model.addAttribute("interviewForm", InterviewForm.empty());
        }
        model.addAttribute("match", skills.matches(List.of(a)).get(a.getId())); // null if nothing to compare
        model.addAttribute("interviews", interviews.forApplication(a.getId()));
        model.addAttribute("interviewTypes", InterviewType.values());
        model.addAttribute("statuses", Status.values());
        model.addAttribute("history", tracker.history(a.getId()));
        return "application";
    }

    /** There is no application or interview with this id. */
    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound() {
        return "error"; // templates/error.html, also used by Spring for other errors
    }
}
