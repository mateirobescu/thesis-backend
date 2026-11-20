package com.mateirobescu.thesis.operations;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

//TODO repeated delete returns 404
public record FileDeleteOperationPayload(
        @NotNull
        UUID fileId
) implements OperationPayload {
}
