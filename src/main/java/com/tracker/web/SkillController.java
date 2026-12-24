package com.tracker.web;

import com.tracker.service.SkillService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Page with the user's own skills. */
@Controller
public class SkillController {
    private final SkillService skills;

    public SkillController(SkillService skills) {
        this.skills = skills;
    }

    @GetMapping("/skills")
    public String skills(Model model) {
        model.addAttribute("skills", String.join(", ", skills.mySkills()));
        model.addAttribute("mySkills", skills.mySkills());
        model.addAttribute("missingSkills", skills.missingSkills());
        return "skills";
    }

    @PostMapping("/skills")
    public String save(@RequestParam String skills) {
        this.skills.setMySkills(skills);
        return "redirect:/skills?saved";
    }
}
