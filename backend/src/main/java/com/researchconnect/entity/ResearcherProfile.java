package com.researchconnect.entity;

import com.researchconnect.enums.ProfileVisibility;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "researcher_profiles")
@Getter
@Setter
@NoArgsConstructor
public class ResearcherProfile {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "biography", columnDefinition = "text")
    private String biography;

    @Column(name = "avatar_url", length = 1000)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "profile_visibility", nullable = false, length = 20)
    private ProfileVisibility profileVisibility =
            ProfileVisibility.PRIVATE;

    @Column(
            name = "availability_timezone",
            nullable = false,
            length = 64
    )
    private String availabilityTimezone = "Asia/Dhaka";

    @OneToMany(
            mappedBy = "researcherProfile",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("category ASC, displayOrder ASC, name ASC")
    private List<ResearcherProfileFocusArea> focusAreas =
            new ArrayList<>();

    @OneToMany(
            mappedBy = "researcherProfile",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ResearcherProfileAvailability> availabilities =
            new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}