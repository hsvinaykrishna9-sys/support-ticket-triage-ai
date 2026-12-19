package com.vinay.triage.web;

import com.vinay.triage.domain.AppUser;
import com.vinay.triage.repo.AppUserRepository;
import com.vinay.triage.service.KnowledgeBaseService;
import com.vinay.triage.web.Dtos.CreateUserRequest;
import com.vinay.triage.web.Dtos.ReindexResponse;
import com.vinay.triage.web.Dtos.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Role: ADMIN")
public class AdminController {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final KnowledgeBaseService knowledgeBase;

    public AdminController(AppUserRepository users, PasswordEncoder encoder, KnowledgeBaseService knowledgeBase) {
        this.users = users;
        this.encoder = encoder;
        this.knowledgeBase = knowledgeBase;
    }

    @GetMapping("/users")
    public List<UserResponse> listUsers() {
        return users.findAll().stream().map(UserResponse::of).toList();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest req) {
        if (users.findByUsername(req.username()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }
        return UserResponse.of(users.save(new AppUser(req.username(), encoder.encode(req.password()), req.role())));
    }

    @PostMapping("/knowledge-base/reindex")
    @Operation(summary = "Re-embed all resolved tickets into the vector store")
    public ReindexResponse reindex() {
        return new ReindexResponse(knowledgeBase.reindex());
    }
}
