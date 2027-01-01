package com.angusyang.baseplate.sample;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {
    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    public record CreateRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description) {}

    public record ApplicationResponse(Long id, String title, String description, String status,
                                      String owner, Instant createdAt, Instant updatedAt,
                                      long version) {
        static ApplicationResponse from(ApplicationRequest app) {
            return new ApplicationResponse(app.getId(), app.getTitle(), app.getDescription(),
                    app.getStatus().name(), app.getOwner(), app.getCreatedAt(),
                    app.getUpdatedAt(), app.getVersion());
        }
    }

    public record PageResponse(List<ApplicationResponse> content, int page, int size,
                               long totalElements, int totalPages) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse create(@Valid @RequestBody CreateRequest request) {
        return ApplicationResponse.from(service.create(request.title(), request.description()));
    }

    @GetMapping
    public PageResponse list(@RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size,
                             @RequestParam(defaultValue = "createdAt") String sort,
                             @RequestParam(defaultValue = "false") boolean ascending) {
        Page<ApplicationRequest> result = service.list(page, size, sort, ascending);
        return new PageResponse(
                result.getContent().stream().map(ApplicationResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages());
    }

    @GetMapping("/{id}")
    public ApplicationResponse get(@PathVariable Long id) {
        return ApplicationResponse.from(service.get(id));
    }

    @PutMapping("/{id}")
    public ApplicationResponse update(@PathVariable Long id,
                                      @Valid @RequestBody CreateRequest request) {
        return ApplicationResponse.from(service.update(id, request.title(), request.description()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PostMapping("/{id}/submit")
    public ApplicationResponse submit(@PathVariable Long id) {
        return ApplicationResponse.from(service.submit(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ApplicationResponse approve(@PathVariable Long id) {
        return ApplicationResponse.from(service.approve(id));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ApplicationResponse reject(@PathVariable Long id) {
        return ApplicationResponse.from(service.reject(id));
    }
}
