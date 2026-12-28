package com.krachelfahd.account.controller;

import com.krachelfahd.account.dto.MovementDtos.*;
import com.krachelfahd.account.model.AccountMovement.State;
import com.krachelfahd.account.service.MovementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/movements")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class MovementController {
    private final MovementService service;
    public MovementController(MovementService service) { this.service=service; }
    @PostMapping("/reserve") public Result reserve(@Valid @RequestBody Reserve request) { return service.reserve(request); }
    @PostMapping("/{id}/{state}") public Result transition(@PathVariable String id,@PathVariable State state) {
        return service.transition(id,state);
    }
}
