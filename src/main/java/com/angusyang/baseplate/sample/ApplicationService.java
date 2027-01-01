package com.angusyang.baseplate.sample;

import com.angusyang.baseplate.platform.audit.Auditable;
import com.angusyang.baseplate.platform.error.ApiException;
import com.angusyang.baseplate.platform.error.ErrorCode;
import com.angusyang.baseplate.platform.security.PatScopes;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static com.angusyang.baseplate.sample.ApplicationRequest.Status;

/**
 * Business service layer. REST controllers call this today; the Phase 2 MCP
 * tools will call the same methods, so authorization, validation, state rules
 * and auditing exist exactly once.
 */
@Service
@Transactional
public class ApplicationService {
    private static final Set<String> SORT_WHITELIST =
            Set.of("createdAt", "updatedAt", "title", "status");

    private final ApplicationRequestRepository repository;

    public ApplicationService(ApplicationRequestRepository repository) {
        this.repository = repository;
    }

    @Auditable(action = "CREATE_APPLICATION", resource = "application")
    public ApplicationRequest create(String title, String description) {
        requireScope(PatScopes.APPLICATIONS_WRITE);
        return repository.save(new ApplicationRequest(title, description, currentUser()));
    }

    @Transactional(readOnly = true)
    public Page<ApplicationRequest> list(int page, int size, String sortField, boolean ascending) {
        requireScope(PatScopes.APPLICATIONS_READ);
        if (!SORT_WHITELIST.contains(sortField)) {
            throw new ApiException(ErrorCode.INVALID_SORT,
                    "Sort field not allowed: " + sortField);
        }
        Sort sort = Sort.by(ascending ? Sort.Direction.ASC : Sort.Direction.DESC, sortField);
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), sort);
        return isAdmin() ? repository.findAll(pageable)
                : repository.findByOwner(currentUser(), pageable);
    }

    @Transactional(readOnly = true)
    public ApplicationRequest get(Long id) {
        requireScope(PatScopes.APPLICATIONS_READ);
        return getInternal(id);
    }

    /**
     * Read without the scope check, for write operations that must load the
     * row first: a write-only PAT may update/delete/submit without also
     * holding the read scope. Ownership rules still apply via callers.
     */
    private ApplicationRequest getInternal(Long id) {
        ApplicationRequest app = find(id);
        requireVisible(app);
        return app;
    }

    @Auditable(action = "UPDATE_APPLICATION", resource = "application")
    public ApplicationRequest update(Long id, String title, String description) {
        requireScope(PatScopes.APPLICATIONS_WRITE);
        ApplicationRequest app = getInternal(id);
        requireOwner(app);
        requireStatus(app, Status.DRAFT);
        app.update(title, description);
        return app;
    }

    @Auditable(action = "DELETE_APPLICATION", resource = "application")
    public void delete(Long id) {
        requireScope(PatScopes.APPLICATIONS_WRITE);
        ApplicationRequest app = getInternal(id);
        requireOwner(app);
        requireStatus(app, Status.DRAFT);
        repository.delete(app);
    }

    @Auditable(action = "SUBMIT_APPLICATION", resource = "application")
    public ApplicationRequest submit(Long id) {
        requireScope(PatScopes.APPLICATIONS_WRITE);
        ApplicationRequest app = getInternal(id);
        requireOwner(app);
        return transition(app, Status.DRAFT, Status.SUBMITTED);
    }

    @Auditable(action = "APPROVE_APPLICATION", resource = "application")
    public ApplicationRequest approve(Long id) {
        return transition(find(id), Status.SUBMITTED, Status.APPROVED);
    }

    @Auditable(action = "REJECT_APPLICATION", resource = "application")
    public ApplicationRequest reject(Long id) {
        return transition(find(id), Status.SUBMITTED, Status.REJECTED);
    }

    private ApplicationRequest transition(ApplicationRequest app, Status from, Status to) {
        if (app.getStatus() != from) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Cannot move from " + app.getStatus() + " to " + to);
        }
        app.transitionTo(to);
        return app;
    }

    private void requireStatus(ApplicationRequest app, Status expected) {
        if (app.getStatus() != expected) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Operation requires status " + expected + " but was " + app.getStatus());
        }
    }

    private ApplicationRequest find(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ApiException(ErrorCode.NOT_FOUND, "Application not found: " + id));
    }

    private void requireVisible(ApplicationRequest app) {
        if (!isAdmin() && !app.getOwner().equals(currentUser())) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Application not found: " + app.getId());
        }
    }

    private void requireOwner(ApplicationRequest app) {
        if (!app.getOwner().equals(currentUser())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Only the owner may perform this operation");
        }
    }

    static String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "anonymous" : auth.getName();
    }

    static boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    /**
     * Scope gate for PAT authentications (identified by SCOPE_ authorities).
     * JWT authentications carry only ROLE_ authorities and are not
     * scope-limited; their behavior is unchanged.
     */
    private void requireScope(String scope) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return;
        }
        boolean pat = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().startsWith(PatScopes.AUTHORITY_PREFIX));
        boolean granted = auth.getAuthorities().stream()
                .anyMatch(a -> PatScopes.authority(scope).equals(a.getAuthority()));
        if (pat && !granted) {
            throw new ApiException(ErrorCode.FORBIDDEN,
                    "Missing required scope: " + scope);
        }
    }
}
