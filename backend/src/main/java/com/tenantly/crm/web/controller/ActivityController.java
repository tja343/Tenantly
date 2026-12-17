package com.tenantly.crm.web.controller;

import com.tenantly.crm.domain.CrmEntityType;
import com.tenantly.crm.service.ActivityService;
import com.tenantly.crm.web.dto.ActivityRequest;
import com.tenantly.crm.web.dto.ActivityResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/activities")
@Tag(name = "Activities")
public class ActivityController {
    private final ActivityService service;
    public ActivityController(ActivityService service) { this.service = service; }
    @PostMapping public ResponseEntity<ActivityResponse> create(@Valid @RequestBody ActivityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
    @GetMapping public List<ActivityResponse> list(@RequestParam CrmEntityType entityType, @RequestParam UUID entityId) {
        return service.listForEntity(entityType, entityId);
    }
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id); return ResponseEntity.noContent().build();
    }
}
