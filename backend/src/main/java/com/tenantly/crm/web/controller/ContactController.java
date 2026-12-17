package com.tenantly.crm.web.controller;

import com.tenantly.crm.service.ContactService;
import com.tenantly.crm.web.dto.ContactRequest;
import com.tenantly.crm.web.dto.ContactResponse;
import com.tenantly.crm.web.dto.CursorPage;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/contacts")
@Tag(name = "Contacts")
public class ContactController {
    private final ContactService service;
    public ContactController(ContactService service) { this.service = service; }
    @PostMapping public ResponseEntity<ContactResponse> create(@Valid @RequestBody ContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
    @GetMapping public CursorPage<ContactResponse> list(@RequestParam(required = false) UUID accountId,
        @RequestParam(required = false) String filterField, @RequestParam(required = false) String filterValue,
        @RequestParam(required = false) String sortField, @RequestParam(defaultValue = "ASC") Sort.Direction direction,
        @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "50") int pageSize) {
        return service.list(accountId, filterField, filterValue, sortField, direction, cursor, pageSize);
    }
    @GetMapping("/{id}") public ContactResponse get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/{id}") public ContactResponse update(@PathVariable UUID id, @Valid @RequestBody ContactRequest request) {
        return service.update(id, request);
    }
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id); return ResponseEntity.noContent().build();
    }
}
