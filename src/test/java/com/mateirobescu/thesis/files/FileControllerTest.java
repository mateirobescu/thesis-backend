package com.mateirobescu.thesis.files;

import com.mateirobescu.thesis.exception.NotFoundException;
import com.mateirobescu.thesis.projects.Project;
import com.mateirobescu.thesis.users.User;
import org.instancio.Instancio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.instancio.Select.field;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the HTTP layer of {@code FileController}: routes, status codes and JSON, with the real exception handler.
 * The security filters are switched off and the service is mocked, so nothing here touches a database or a token.
 * Creating a file reads the current user from the security context, so the tests put one there.
 */
@WebMvcTest(FileController.class)
@AutoConfigureMockMvc(addFilters = false)
class FileControllerTest {

    private static final UUID CURRENT_USER_ID = UUID.randomUUID();
    private static final String PATH = "src/Main.java";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FileService fileService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(CURRENT_USER_ID.toString(), null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private File file(UUID id, UUID projectId, String path, UUID ownerId) {
        Project project = Instancio.of(Project.class).set(field(Project::getId), projectId).create();
        User owner = Instancio.of(User.class).set(field(User::getId), ownerId).create();
        return Instancio.of(File.class)
                .set(field(File::getId), id)
                .set(field(File::getProject), project)
                .set(field(File::getPath), path)
                .set(field(File::getOwner), owner)
                .create();
    }

    @Nested
    class GetFile {

        @Test
        void should_returnTheFile_whenFileExistsInTheProject() throws Exception {
            UUID id = UUID.randomUUID();
            UUID projectId = UUID.randomUUID();
            UUID ownerId = UUID.randomUUID();
            when(fileService.getFileById(projectId, id)).thenReturn(file(id, projectId, PATH, ownerId));

            mockMvc.perform(get("/projects/{projectId}/files/{id}", projectId, id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id.toString()))
                    .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                    .andExpect(jsonPath("$.path").value(PATH))
                    .andExpect(jsonPath("$.ownerId").value(ownerId.toString()));
        }

        @Test
        void should_return404_whenFileDoesNotExistInTheProject() throws Exception {
            UUID id = UUID.randomUUID();
            UUID projectId = UUID.randomUUID();
            when(fileService.getFileById(projectId, id)).thenThrow(new NotFoundException("File", id));

            mockMvc.perform(get("/projects/{projectId}/files/{id}", projectId, id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        void should_return400_whenFileIdIsNotAUuid() throws Exception {
            mockMvc.perform(get("/projects/{projectId}/files/not-a-uuid", UUID.randomUUID()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("TYPE_MISMATCH"));

            verifyNoInteractions(fileService);
        }
    }

    @Nested
    class GetFileByPath {

        @Test
        void should_returnTheFileAtThePath_whenFileExists() throws Exception {
            UUID projectId = UUID.randomUUID();
            File found = file(UUID.randomUUID(), projectId, PATH, UUID.randomUUID());
            when(fileService.getFileByPath(projectId, PATH)).thenReturn(found);

            mockMvc.perform(get("/projects/{projectId}/files/by-path", projectId).param("path", PATH))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(found.getId().toString()))
                    .andExpect(jsonPath("$.path").value(PATH));

            verify(fileService, never()).getFileById(any(), any());
        }

        @Test
        void should_return404_whenNoFileIsAtThePath() throws Exception {
            UUID projectId = UUID.randomUUID();
            when(fileService.getFileByPath(projectId, PATH)).thenThrow(new NotFoundException("File", PATH));

            mockMvc.perform(get("/projects/{projectId}/files/by-path", projectId).param("path", PATH))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        void should_return400_whenThePathParameterIsMissing() throws Exception {
            mockMvc.perform(get("/projects/{projectId}/files/by-path", UUID.randomUUID()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

            verifyNoInteractions(fileService);
        }
    }

    @Nested
    class GetFiles {

        @Test
        void should_returnTheFilesOfTheProject_whenListing() throws Exception {
            UUID projectId = UUID.randomUUID();
            when(fileService.getFilesByProject(projectId)).thenReturn(List.of(
                    file(UUID.randomUUID(), projectId, PATH, UUID.randomUUID()),
                    file(UUID.randomUUID(), projectId, "src/Other.java", UUID.randomUUID())));

            mockMvc.perform(get("/projects/{projectId}/files", projectId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.files.length()").value(2))
                    .andExpect(jsonPath("$.files[0].path").value(PATH))
                    .andExpect(jsonPath("$.files[1].path").value("src/Other.java"));
        }

        @Test
        void should_returnAnEmptyList_whenTheProjectHasNoFiles() throws Exception {
            UUID projectId = UUID.randomUUID();
            when(fileService.getFilesByProject(projectId)).thenReturn(List.of());

            mockMvc.perform(get("/projects/{projectId}/files", projectId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.files.length()").value(0));
        }

        @Test
        void should_return404_whenTheProjectDoesNotExist() throws Exception {
            UUID projectId = UUID.randomUUID();
            when(fileService.getFilesByProject(projectId)).thenThrow(new NotFoundException("Project", projectId));

            mockMvc.perform(get("/projects/{projectId}/files", projectId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }
    }
}
