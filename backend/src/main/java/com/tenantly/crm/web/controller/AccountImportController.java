package com.tenantly.crm.web.controller;

import com.tenantly.crm.service.AccountImportService;
import com.tenantly.crm.web.dto.ImportJobResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/imports/accounts")
@Tag(name = "Imports")
public class AccountImportController {
    private final AccountImportService imports;
    public AccountImportController(AccountImportService imports) { this.imports = imports; }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportJobResponse> submit(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(imports.submitAccounts(file));
    }

    @GetMapping("/{id}")
    public ImportJobResponse get(@PathVariable UUID id) { return imports.get(id); }
}
