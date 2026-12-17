package com.tenantly.crm.web.controller;

import com.tenantly.crm.service.AccountService;
import com.tenantly.crm.web.dto.AccountRequest;
import com.tenantly.crm.web.dto.AccountResponse;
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
@RequestMapping("/api/v1/accounts")
@Tag(name = "Accounts")
public class AccountController {
    private final AccountService service;
    public AccountController(AccountService service) { this.service = service; }
    @PostMapping public ResponseEntity<AccountResponse> create(@Valid @RequestBody AccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
    @GetMapping public CursorPage<AccountResponse> list(@RequestParam(required = false) String filterField,
        @RequestParam(required = false) String filterValue, @RequestParam(required = false) String sortField,
        @RequestParam(defaultValue = "ASC") Sort.Direction direction, @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "50") int pageSize) {
        return service.list(filterField, filterValue, sortField, direction, cursor, pageSize);
    }
    @GetMapping("/{id}") public AccountResponse get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/{id}") public AccountResponse update(@PathVariable UUID id, @Valid @RequestBody AccountRequest request) {
        return service.update(id, request);
    }
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id); return ResponseEntity.noContent().build();
    }
}
