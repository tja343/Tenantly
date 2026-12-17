package com.tenantly.crm.web.controller;

import com.tenantly.crm.domain.LeadStatus;
import com.tenantly.crm.web.dto.CursorPage;
import com.tenantly.crm.service.LeadService;
import com.tenantly.crm.web.dto.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Sort;

@RestController
@RequestMapping("/api/v1/leads")
@Tag(name = "Leads")
public class LeadController {
    private final LeadService service;
    public LeadController(LeadService service) { this.service = service; }
    @PostMapping public ResponseEntity<LeadResponse> create(@Valid @RequestBody LeadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
    @GetMapping public CursorPage<LeadResponse> list(@RequestParam(required = false) LeadStatus status,
        @RequestParam(required = false) String filterField, @RequestParam(required = false) String filterValue,
        @RequestParam(required = false) String sortField, @RequestParam(defaultValue = "ASC") Sort.Direction direction,
        @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "50") int pageSize) {
        return service.list(status, filterField, filterValue, sortField, direction, cursor, pageSize);
    }
    @GetMapping("/{id}") public LeadResponse get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/{id}") public LeadResponse update(@PathVariable UUID id, @Valid @RequestBody LeadRequest request) {
        return service.update(id, request);
    }
    @PostMapping("/{id}/convert") public ConvertLeadResponse convert(@PathVariable UUID id,
        @Valid @RequestBody(required = false) ConvertLeadRequest request) { return service.convert(id, request); }
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id); return ResponseEntity.noContent().build();
    }
}
