package com.tracker.web;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.service.TrackerService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;
import java.util.NoSuchElementException;

/** Pages with applications. */
@Controller
public class ApplicationController {
    private final TrackerService tracker;

    public ApplicationController(TrackerService tracker) {
        this.tracker = tracker;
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
        List<Application> applications = company.isBlank() ? tracker.all() : tracker.searchByCompany(company);
        if (status != null) {
            applications = applications.stream().filter(a -> a.getStatus() == status).toList();
        }
        model.addAttribute("applications", applications);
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
     * Saves a new application. After saving, the browser is redirected to another page,
     * so that refreshing it doesn't send the form again.
     */
    @PostMapping("/applications")
    public String add(ApplicationForm form, Model model) {
        try {
            Application a = tracker.add(form.company(), form.position(), form.url(), form.notes(), form.date());
            return "redirect:/applications/" + a.getId() + "?saved";
        } catch (IllegalArgumentException e) {
            model.addAttribute("form", form);
            model.addAttribute("error", e.getMessage());
            return "new-application";
        }
    }

    /** One application: edit form, status and history. */
    @GetMapping("/applications/{id}")
    public String details(@PathVariable long id, Model model) {
        return detailsPage(tracker.get(id), null, null, model);
    }

    @PostMapping("/applications/{id}")
    public String update(@PathVariable long id, ApplicationForm form, Model model) {
        Application a = tracker.get(id);
        try {
            tracker.updateDetails(id, form.company(), form.position(), form.url(), form.notes(), form.date());
            return "redirect:/applications/" + id + "?saved";
        } catch (IllegalArgumentException e) {
            return detailsPage(a, form, e.getMessage(), model);
        }
    }

    @PostMapping("/applications/{id}/status")
    public String changeStatus(@PathVariable long id, @RequestParam Status status,
                               @RequestParam(defaultValue = "") String comment) {
        tracker.changeStatus(id, status, comment);
        return "redirect:/applications/" + id + "?saved";
    }

    /** @param form what the user typed if it couldn't be saved; {@code null} shows the saved values */
    private String detailsPage(Application a, ApplicationForm form, String error, Model model) {
        model.addAttribute("app", a); // the name "application" is reserved in Thymeleaf
        model.addAttribute("form", form == null ? ApplicationForm.of(a) : form);
        model.addAttribute("error", error);
        model.addAttribute("statuses", Status.values());
        model.addAttribute("history", tracker.history(a.getId()));
        return "application";
    }

    /** There is no application with this id. */
    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound() {
        return "error"; // templates/error.html, also used by Spring for other errors
    }
}
