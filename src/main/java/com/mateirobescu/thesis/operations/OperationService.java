package com.mateirobescu.thesis.operations;

import com.mateirobescu.thesis.exception.NotFoundException;
import com.mateirobescu.thesis.files.File;
import com.mateirobescu.thesis.files.FileCreateCommand;
import com.mateirobescu.thesis.files.FileService;
import com.mateirobescu.thesis.projects.Project;
import com.mateirobescu.thesis.projects.ProjectService;
import com.mateirobescu.thesis.users.User;
import com.mateirobescu.thesis.users.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
//TODO different mapper?
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class OperationService {

    private final OperationRepository operationRepository;
    private final ProjectService projectService;
    private final UserService userService;
    private final FileService fileService;
    private final ObjectMapper objectMapper;
    private final OperationPayloadParser payloadParser;

    public OperationService(
            OperationRepository operationRepository,
            ProjectService projectService,
            UserService userService, FileService fileService,
            ObjectMapper objectMapper,
            OperationPayloadParser payloadParser
    ) {
        this.operationRepository = operationRepository;
        this.projectService = projectService;
        this.userService = userService;
        this.fileService = fileService;
        this.objectMapper = objectMapper;
        this.payloadParser = payloadParser;
    }

    /**
     * Records an operation in a project. The payload is parsed and validated first, so malformed input fails before
     * anything is loaded or locked; the stored payload is the parsed one, which drops unknown fields.
     *
     * @throws com.mateirobescu.thesis.exception.InvalidPayloadException if the payload does not match the type
     */
    @Transactional
    public Operation createOperation(OperationCreateCommand command) {
        OperationPayload payload = payloadParser.parse(command.type(), command.payload());

        //TODO these 2 queries might be useless
        User user = userService.getUserById(command.userId());
        Project project = projectService.getProjectWithNewSeq(command.projectId());

        Operation operation = Operation.builder()
                .project(project)
                .user(user)
                .seq(project.getSeq())
                .clientSeq(command.clientSeq())
                .clientTimestamp(command.clientTimestamp())
                .type(command.type())
                //TODO maybe just do command.payload() but would have to check disadvantages
                .payload(objectMapper.valueToTree(payload))
                .build();

        //TODO maybe handle an error here?
        Operation savedOperation = operationRepository.save(operation);
        log.info("Operation created id={}", savedOperation.getId());

        handleOperation(operation);

        return savedOperation;
    }

    public void handleOperation(Operation operation) {
        switch (operation.getType()) {
            //TODO check that the file exists in the project (and is not deleted), and add tests for it
            case FILE_UPDATE -> {}
            case FILE_CREATE -> handleFileCreateOperation(operation);
            case FILE_DELETE -> handleFileDeleteOperation(operation);
        }
    }

    public void handleFileCreateOperation(Operation operation) {
        FileCreateOperationPayload payload = objectMapper.treeToValue(operation.getPayload(), FileCreateOperationPayload.class);
        fileService.createFile(FileCreateCommand.of(
                operation.getProject().getId(), payload.fileId(), payload.path(), operation.getUser().getId()));
    }

    //TODO a repeated delete throws NotFound and rolls the operation back, maybe it should be idempotent; the test
    // should_rollBackTheOperation_whenTheFileIsDeletedTwice in OperationIntegrationTest pins the current behaviour
    public void handleFileDeleteOperation(Operation operation) {
        FileDeleteOperationPayload payload = objectMapper.treeToValue(operation.getPayload(), FileDeleteOperationPayload.class);
        fileService.deleteFile(operation.getProject().getId(), payload.fileId());
    }

    /**
     * Returns the operation of a project with the given seq.
     *
     * @throws com.mateirobescu.thesis.exception.NotFoundException if there is no such project, including when it is
     *                                                             soft-deleted, or the project has no operation with
     *                                                             this seq
     */
    public Operation getOperationBySeq(UUID projectId, Long seq) {
        Project project = projectService.getProjectById(projectId);
        return operationRepository.findByProjectAndSeq(project, seq)
                .orElseThrow(() -> new NotFoundException("Operation", seq));
    }

    /**
     * Lists the operations of a project recorded after the given seq, oldest first.
     *
     * @throws com.mateirobescu.thesis.exception.NotFoundException if there is no such project, including when it is
     *                                                             soft-deleted
     */
    //TODO pagination should be handled with a limit, will se later exactly how
    public List<Operation> getProjectOperationsWithSeqGreaterThan(UUID projectId, Long seq) {
        Project project = projectService.getProjectById(projectId);
        return operationRepository.findByProjectAndSeqGreaterThanOrderBySeqAsc(project, seq);
    }

    //TODO also maybe file creation and deletion should maybe be an operation
}


