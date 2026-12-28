package com.hyope.hyopeserver.controller;

import com.hyope.hyopeserver.dto.guardian.GuardianPatchRequest;
import com.hyope.hyopeserver.dto.guardian.GuardianResponse;
import com.hyope.hyopeserver.entity.Guardian;
import com.hyope.hyopeserver.service.GuardianService;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


@RestController
@Slf4j
@AllArgsConstructor
@RequestMapping("/guardians")
public class GuardianController {
    private final GuardianService guardianService;

    //GET

    @GetMapping("/{id}")
    @PreAuthorize("@access.self(#id)")
    public ResponseEntity<GuardianResponse> read(@PathVariable Long id){
        Guardian guardian = guardianService.read(id);
        return ResponseEntity.ok(GuardianResponse.createGuardianResponseDto(guardian));
    }

    @GetMapping("/me")
    public ResponseEntity<GuardianResponse> readMe(Authentication authentication){
        Guardian guardian = guardianService.readByLoginId(authentication.getName());
        return ResponseEntity.ok(GuardianResponse.createGuardianResponseDto(guardian));
    }

    //PATCH
    @PatchMapping("/{id}")
    @PreAuthorize("@access.self(#id)")
    public ResponseEntity<GuardianResponse> update(@PathVariable Long id, @RequestBody GuardianPatchRequest dto){
        Guardian updated = guardianService.update(id, dto);
        return ResponseEntity.status(HttpStatus.OK)
                .body(GuardianResponse.createGuardianResponseDto(updated));
    }

    //DELETE
    @DeleteMapping("/{id}")
    @PreAuthorize("@access.self(#id)")
    public ResponseEntity<Void> delete(@PathVariable Long id){
        guardianService.delete(id);
        return ResponseEntity.noContent().build();
    }
}