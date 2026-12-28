package com.krachelfahd.transaction.audit;

import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/audit")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class AuditController {
    private final AuditRepository repository;
    public AuditController(AuditRepository repository) { this.repository=repository; }
    @GetMapping("/transactions/{id}") public List<AuditEntry> transaction(@PathVariable String id) {
        return repository.findByTransactionIdOrderByOccurredAtAsc(id);
    }
    @GetMapping("/transactions") public List<AuditEntry> list() { return repository.findAll(); }
}
