package edu.sst.volunteershifthub.dto;

import java.util.Set;

public record VolunteerShiftReplaceRequest(String title, String description, Set<String> tags, Long ownerId) {}
