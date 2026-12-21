package com.krachelfahd.transaction.controller;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class TransactionExceptionHandler {
    @ExceptionHandler(io.github.resilience4j.circuitbreaker.CallNotPermittedException.class)
    public ResponseEntity<ProblemDetail> circuitOpen(Exception ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "Service partenaire temporairement indisponible."));
    }
    @ExceptionHandler(feign.FeignException.class)
    public ResponseEntity<ProblemDetail> dependency(feign.FeignException ex) {
        HttpStatus status = ex.status() >= 400 && ex.status() < 500
                ? HttpStatus.valueOf(ex.status()) : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status,
                "Le service partenaire a refusé ou n'a pas pu traiter la demande."));
    }
    @ExceptionHandler({IllegalStateException.class, IllegalArgumentException.class, CommandExecutionException.class})
    public ResponseEntity<ProblemDetail> invalid(Exception ex) {
        ProblemDetail problem=ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                ex.getMessage()==null ? "Transition impossible" : ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }
}
