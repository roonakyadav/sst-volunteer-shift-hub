package edu.sst.volunteershifthub.dto;

import java.util.Set;

public record OrganizerProfileReplaceRequest(String organizationName, String email, String mission, Set<String> causes) {}
