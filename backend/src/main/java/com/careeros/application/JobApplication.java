package com.careeros.application;

import jakarta.persistence.*;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "job_applications")
class JobApplication {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;
    UUID userId;
    String company;
    String jobTitle;
    String description;
    String jobUrl;
    String location;
    String employmentType;
    LocalDate appliedOn;
    LocalDate deadline;
    String salary;
    String source;
    @Enumerated(EnumType.STRING)
    Stage status;
    String notes;
    UUID resumeId;
    Instant createdAt;
    Instant updatedAt;
}
