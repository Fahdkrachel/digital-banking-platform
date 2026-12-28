package com.krachelfahd.transaction.controller;

import com.krachelfahd.transaction.dto.TransactionDtos.*;
import com.krachelfahd.transaction.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/transactions")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class TransactionController {
    private final TransactionService service;
    public TransactionController(TransactionService service) { this.service=service; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> create(@Valid @RequestBody Create request) {
        return Map.of("id",service.create(request),"status","PENDING");
    }
    @GetMapping public List<View> list(@RequestParam(required=false) String accountId) { return service.list(accountId); }
    @GetMapping("/{id}") public View get(@PathVariable String id) { return service.get(id); }
    @PostMapping("/{id}/complete") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@PathVariable String id) { service.complete(id); }
    @PostMapping("/{id}/fail") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fail(@PathVariable String id,@Valid @RequestBody Reason reason) { service.fail(id,reason.reason()); }
    @PostMapping("/{id}/cancel") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable String id,@Valid @RequestBody Reason reason) { service.cancel(id,reason.reason()); }
    @PostMapping("/{id}/reverse") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reverse(@PathVariable String id,@Valid @RequestBody Reason reason) { service.reverse(id,reason.reason()); }
}
