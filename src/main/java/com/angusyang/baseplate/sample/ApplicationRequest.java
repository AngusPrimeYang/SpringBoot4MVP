package com.angusyang.baseplate.sample;

import com.angusyang.baseplate.platform.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "application_requests")
public class ApplicationRequest extends BaseEntity {
    public enum Status { DRAFT, SUBMITTED, APPROVED, REJECTED }

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.DRAFT;

    @Column(nullable = false)
    private String owner;

    protected ApplicationRequest() {}

    public ApplicationRequest(String title, String description, String owner) {
        this.title = title;
        this.description = description;
        this.owner = owner;
    }

    public void update(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public void transitionTo(Status target) {
        this.status = target;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Status getStatus() { return status; }
    public String getOwner() { return owner; }
}
