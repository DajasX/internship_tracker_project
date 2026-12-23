package com.tracker.web;

import com.tracker.service.SkillService;
import com.tracker.service.StatisticsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Page with statistics. */
@Controller
public class StatisticsController {
    private final StatisticsService statistics;
    private final SkillService skills;

    public StatisticsController(StatisticsService statistics, SkillService skills) {
        this.statistics = statistics;
        this.skills = skills;
    }

    @GetMapping("/statistics")
    public String statistics(Model model) {
        model.addAttribute("stats", statistics.calculate());
        model.addAttribute("missingSkills", skills.missingSkills());
        return "statistics";
    }
}
