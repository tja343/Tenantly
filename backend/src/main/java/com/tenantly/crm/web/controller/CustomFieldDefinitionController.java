package com.tenantly.crm.web.controller;

import com.tenantly.crm.domain.CustomFieldObjectType;
import com.tenantly.crm.service.CustomFieldDefinitionService;
import com.tenantly.crm.web.dto.CreateCustomFieldDefinitionRequest;
import com.tenantly.crm.web.dto.CustomFieldDefinitionResponse;
import com.tenantly.crm.web.dto.UpdateCustomFieldDefinitionRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/custom-fields")
@Tag(name = "Custom fields")
public class CustomFieldDefinitionController {
    private final CustomFieldDefinitionService service;
    public CustomFieldDefinitionController(CustomFieldDefinitionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<CustomFieldDefinitionResponse> create(@Valid @RequestBody CreateCustomFieldDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public List<CustomFieldDefinitionResponse> list(@RequestParam CustomFieldObjectType objectType) {
        return service.list(objectType);
    }

    @PutMapping("/{id}")
    public CustomFieldDefinitionResponse update(@PathVariable UUID id,
        @Valid @RequestBody UpdateCustomFieldDefinitionRequest request) { return service.update(id, request); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) { service.delete(id); return ResponseEntity.noContent().build(); }
}
