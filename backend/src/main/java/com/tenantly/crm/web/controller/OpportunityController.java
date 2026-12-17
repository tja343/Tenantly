package com.tenantly.crm.web.controller;

import com.tenantly.crm.domain.OpportunityStage;
import com.tenantly.crm.service.OpportunityService;
import com.tenantly.crm.web.dto.OpportunityRequest;
import com.tenantly.crm.web.dto.OpportunityResponse;
import com.tenantly.crm.web.dto.CursorPage;
import com.tenantly.crm.web.dto.UpdateOpportunityStageRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Sort;

@RestController
@RequestMapping("/api/v1/opportunities")
@Tag(name = "Opportunities")
public class OpportunityController {
    private final OpportunityService service;
    public OpportunityController(OpportunityService service) { this.service = service; }
    @PostMapping public ResponseEntity<OpportunityResponse> create(@Valid @RequestBody OpportunityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
    @GetMapping public CursorPage<OpportunityResponse> list(@RequestParam(required = false) OpportunityStage stage,
        @RequestParam(required = false) UUID accountId, @RequestParam(required = false) String filterField,
        @RequestParam(required = false) String filterValue, @RequestParam(required = false) String sortField,
        @RequestParam(defaultValue = "ASC") Sort.Direction direction, @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "50") int pageSize) {
        return service.list(stage, accountId, filterField, filterValue, sortField, direction, cursor, pageSize);
    }
    @GetMapping("/{id}") public OpportunityResponse get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/{id}") public OpportunityResponse update(@PathVariable UUID id, @Valid @RequestBody OpportunityRequest request) {
        return service.update(id, request);
    }
    @PatchMapping("/{id}/stage") public OpportunityResponse updateStage(@PathVariable UUID id,
        @Valid @RequestBody UpdateOpportunityStageRequest request) { return service.updateStage(id, request.stage()); }
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id); return ResponseEntity.noContent().build();
    }
}
