package com.mateirobescu.thesis.operations;

import com.mateirobescu.thesis.validation.ValidPath;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record FileCreateOperationPayload(
        @NotNull
        UUID fileId,

        @NotBlank
        @ValidPath
        String path,

        //can be an empty string
        @NotNull
        String content

) implements OperationPayload {
}
