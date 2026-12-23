package com.insectwood.devflow.web;

import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.project.MemberService;
import com.insectwood.devflow.project.ProjectRole;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DES-API-010 to 012 (REQ-002). */
@RestController
@RequestMapping("/api/projects/{projectId}/members")
public class MemberController {

    private final MemberService members;

    MemberController(MemberService members) {
        this.members = members;
    }

    record AddRoleRequest(String loginId, String role) {
    }

    @GetMapping
    List<MemberService.Member> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
        return members.list(projectId, userId);
    }

    @PostMapping
    ResponseEntity<MemberService.Member> addRole(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
            @RequestBody AddRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(members.addRole(projectId, userId, request.loginId(), request.role()));
    }

    @DeleteMapping("/{memberId}/{role}")
    ResponseEntity<Void> removeRole(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
            @PathVariable UUID memberId, @PathVariable ProjectRole role) {
        members.removeRole(projectId, userId, memberId, role);
        return ResponseEntity.noContent().build();
    }
}
