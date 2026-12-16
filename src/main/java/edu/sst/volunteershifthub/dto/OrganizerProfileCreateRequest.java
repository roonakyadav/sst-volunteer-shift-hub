package edu.sst.volunteershifthub.dto;

import java.util.Set;

public record OrganizerProfileCreateRequest(String organizationName, String email, String mission, Set<String> causes) {}
