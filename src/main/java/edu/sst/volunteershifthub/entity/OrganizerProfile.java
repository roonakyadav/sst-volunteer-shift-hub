package edu.sst.volunteershifthub.entity;

import jakarta.persistence.*;
import java.util.*;

@Entity
@Table(name = "organizer_profiles")
public class OrganizerProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String organizationName;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(nullable = false, length = 2000)
    private String mission;

    @ElementCollection
    @CollectionTable(name = "organizer_profiles_tags", joinColumns = @JoinColumn(name = "record_id"))
    @Column(name = "tag", nullable = false, length = 100)
    private Set<String> causes = new LinkedHashSet<>();

    public OrganizerProfile() {}

    public Long getId() { return id; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String value) { this.organizationName = value; }
    public String getEmail() { return email; }
    public void setEmail(String value) { this.email = value; }
    public String getMission() { return mission; }
    public void setMission(String value) { this.mission = value; }
    public Set<String> getCauses() { return causes; }
    public void setCauses(Set<String> value) { this.causes.clear(); this.causes.addAll(value); }
}
