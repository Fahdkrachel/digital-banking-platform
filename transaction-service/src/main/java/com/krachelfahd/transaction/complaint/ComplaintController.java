package com.krachelfahd.transaction.complaint;

import com.krachelfahd.transaction.complaint.ComplaintDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/complaints")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class ComplaintController {
    private final ComplaintService service;
    public ComplaintController(ComplaintService service) { this.service=service; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public View open(@Valid @RequestBody Open request) { return service.open(request); }
    @GetMapping public List<View> list() { return service.list(); }
    @GetMapping("/{id}") public View get(@PathVariable String id) { return service.get(id); }
    @PostMapping("/{id}/review") public View review(@PathVariable String id) { return service.review(id); }
    @PostMapping("/{id}/accept") public View accept(@PathVariable String id,@Valid @RequestBody Decision decision) {
        return service.decide(id,decision,true);
    }
    @PostMapping("/{id}/reject") public View reject(@PathVariable String id,@Valid @RequestBody Decision decision) {
        return service.decide(id,decision,false);
    }
}
