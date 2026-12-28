package com.krachelfahd.rag.controller;

import com.krachelfahd.rag.ingestion.PdfIngestionService;
import com.krachelfahd.rag.service.RagService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.io.IOException;

@RestController
@RequestMapping("/api/rag")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class RagController {
    private final PdfIngestionService ingestion;
    private final RagService rag;
    public RagController(PdfIngestionService ingestion, RagService rag) {
        this.ingestion = ingestion; this.rag = rag;
    }

    @PostMapping("/ingest")
    public PdfIngestionService.IngestionResult ingest(@RequestParam(defaultValue = "false") boolean describeImages) {
        try { return ingestion.ingest(describeImages); }
        catch (IOException | IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Ingestion indisponible", e);
        }
    }

    @PostMapping("/ask")
    public RagService.Answer ask(@Valid @RequestBody Question request) {
        return rag.ask(request.question());
    }

    public record Question(@NotBlank String question) {}
}
