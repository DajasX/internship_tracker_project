package com.tracker.web;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.service.TrackerService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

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
}
