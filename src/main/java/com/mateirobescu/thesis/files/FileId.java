package com.mateirobescu.thesis.files;

import java.util.UUID;

/**
 * Primary key of a {@link File}: the file id the client generated together with the project it belongs to, so an
 * id only has to be unique inside its project. Used as the {@code @IdClass} of {@code File}, which is why its
 * components are named like the key attributes there; {@code project} holds the id of the project, not the entity.
 *
 * @param id      the id of the file
 * @param project the id of the project the file belongs to
 */
public record FileId(UUID id, UUID project) {
}
