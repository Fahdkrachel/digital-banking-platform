package com.krachelfahd.kguard.controller;

import com.krachelfahd.kguard.dto.RiskDtos.*;
import com.krachelfahd.kguard.service.RiskAssessmentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/risks")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class RiskController {
    private final RiskAssessmentService service;
    public RiskController(RiskAssessmentService service) { this.service=service; }
    @PostMapping public Assessment assess(@Valid @RequestBody Assess request) { return service.assess(request); }
    @GetMapping public List<Assessment> list() { return service.list(); }
    @GetMapping("/pending") public List<Assessment> pending() { return service.pending(); }
    @GetMapping("/{id}") public Assessment get(@PathVariable String id) { return service.get(id); }
    @PostMapping("/{id}/confirm") public Assessment confirm(@PathVariable String id,@Valid @RequestBody Review review) {
        return service.review(id,review,true);
    }
    @PostMapping("/{id}/review") public Assessment review(@PathVariable String id,@Valid @RequestBody Review review) {
        return service.review(id,review,false);
    }
}
