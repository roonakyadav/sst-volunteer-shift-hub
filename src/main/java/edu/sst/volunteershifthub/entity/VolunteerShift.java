package edu.sst.volunteershifthub.entity;

import jakarta.persistence.*;
import java.util.*;

@Entity
@Table(name = "volunteer_shifts")
public class VolunteerShift {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private OrganizerProfile owner;

    @ElementCollection
    @CollectionTable(name = "volunteer_shifts_tags", joinColumns = @JoinColumn(name = "record_id"))
    @Column(name = "tag", nullable = false, length = 100)
    private Set<String> tags = new LinkedHashSet<>();

    public VolunteerShift() {}

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String value) { this.title = value; }
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }
    public OrganizerProfile getOwner() { return owner; }
    public void setOwner(OrganizerProfile value) { this.owner = value; }
    public Set<String> getTags() { return tags; }
    public void setTags(Set<String> value) { this.tags.clear(); this.tags.addAll(value); }
}
