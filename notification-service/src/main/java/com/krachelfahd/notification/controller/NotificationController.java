package com.krachelfahd.notification.controller;

import com.krachelfahd.notification.dto.NotificationDtos.*;
import com.krachelfahd.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service=service; }
    @PostMapping @ResponseStatus(HttpStatus.ACCEPTED)
    public Response send(@Valid @RequestBody Send request) { return service.enqueue(request); }
    @GetMapping public List<Response> list() { return service.list(); }
    @GetMapping("/{id}") public Response get(@PathVariable String id) { return service.get(id); }
    @PostMapping("/{id}/retry") public Response retry(@PathVariable String id) { return service.retry(id); }
}
