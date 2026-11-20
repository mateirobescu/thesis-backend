package com.mateirobescu.thesis.files;

import java.util.UUID;

/**
 * Data needed to create a file in a project.
 */
public record FileCreateCommand(
        UUID projectId,
        UUID fileId,
        String path,
        UUID ownerId
) {
    public static FileCreateCommand of(UUID projectId, UUID fileId, String path, UUID ownerId) {
        return new FileCreateCommand(projectId, fileId, path, ownerId);
    }
}
