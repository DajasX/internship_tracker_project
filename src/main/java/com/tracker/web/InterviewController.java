package com.tracker.web;

import com.tracker.service.InterviewService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDateTime;

/** Page with upcoming interviews. They are added and deleted on the application page. */
@Controller
public class InterviewController {
    private final InterviewService interviews;

    public InterviewController(InterviewService interviews) {
        this.interviews = interviews;
    }

    @GetMapping("/interviews")
    public String upcoming(Model model) {
        model.addAttribute("upcoming", interviews.upcoming(LocalDateTime.now()));
        return "interviews";
    }
}
