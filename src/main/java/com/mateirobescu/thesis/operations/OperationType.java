package com.mateirobescu.thesis.operations;

/**
 * The kind of an operation. Each type names the class its payload is parsed into; a {@code null} class means the
 * type is not accepted yet.
 */
public enum OperationType {
    FILE_UPDATE(FileOperationPayload.class),
    FILE_CREATE(FileCreateOperationPayload.class),
    FILE_DELETE(FileDeleteOperationPayload.class),
    TERMINAL(null);

    private final Class<? extends OperationPayload> payloadClass;

    OperationType(Class<? extends OperationPayload> payloadClass) {
        this.payloadClass = payloadClass;
    }

    public Class<? extends OperationPayload> payloadClass() {
        return payloadClass;
    }
}
