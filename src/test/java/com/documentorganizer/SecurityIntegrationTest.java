package com.documentorganizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import com.documentorganizer.dto.RegisterRequest;
import com.documentorganizer.repository.UserRepository;
import com.documentorganizer.service.UserService;
import com.documentorganizer.service.FolderService;
import com.documentorganizer.service.DocumentService;
import com.documentorganizer.service.TagService;
import com.documentorganizer.dto.FolderRequest;
import com.documentorganizer.dto.DocumentRequest;
import com.documentorganizer.dto.TagRequest;
import com.documentorganizer.entity.DocumentType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:security-test;DB_CLOSE_DELAY=-1",
        "app.upload.dir=target/security-test-uploads"})
@AutoConfigureMockMvc
@Transactional
class SecurityIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired UserService userService;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired FolderService folders;
    @Autowired DocumentService documents;
    @Autowired TagService tags;

    @BeforeEach
    void registerUser() {
        userService.register(new RegisterRequest("student", "ExamPassword123!"));
    }

    @Test
    void registrationStoresBCryptHashAndUserCanAuthenticate() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"new-user\",\"password\":\"StrongPassword123!\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("new-user"))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
        String hash = users.findByUsername("new-user").orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("$2");
        assertThat(passwordEncoder.matches("StrongPassword123!", hash)).isTrue();
        mvc.perform(get("/api/profile").with(httpBasic("new-user", "StrongPassword123!")))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateRegistrationReturns409() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"student\",\"password\":\"AnotherPassword123!\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void passwordByteLimitReturns400() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"unicode-user\",\"password\":\"" + "ა".repeat(30) + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void anonymousReadsArePublic() throws Exception {
        for (String path : new String[]{"/api/folders", "/api/documents", "/api/tags", "/upload.html"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
    }

    @Test
    void anonymousWritesAndProfileReturnJson401() throws Exception {
        mvc.perform(get("/api/profile")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401)).andExpect(header().exists("WWW-Authenticate"));
        mvc.perform(post("/api/folders").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Private\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(put("/api/tags/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/documents/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongCredentialsReturnJson401() throws Exception {
        for (String username : new String[]{"student", "missing-user"}) {
            mvc.perform(get("/api/profile").with(httpBasic(username, "wrong-password")))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void profileDoesNotCreateSessionOrExposePassword() throws Exception {
        var result = mvc.perform(get("/api/profile").with(httpBasic("student", "ExamPassword123!")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("student"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();
        mvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedWriteWorksWithoutCsrfToken() throws Exception {
        mvc.perform(post("/api/folders").with(httpBasic("student", "ExamPassword123!"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Exam folder\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Exam folder"));
    }

    @Test
    void malformedJsonAndInvalidParametersReturnStructured400() throws Exception {
        mvc.perform(post("/api/folders").with(httpBasic("student", "ExamPassword123!"))
                .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mvc.perform(get("/api/documents/not-a-number")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mvc.perform(get("/api/documents/expiring?days=-1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void nonJsonWriteIsRejected() throws Exception {
        mvc.perform(post("/api/folders").with(httpBasic("student", "ExamPassword123!"))
                .contentType(MediaType.APPLICATION_XML).content("<folder/>"))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void swaggerIsPublicAndDescribesAuthentication() throws Exception {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.paths['/api/profile'].get.security[0].basicAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/folders'].post.security[0].basicAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/folders'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").doesNotExist());
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
    }

    @Test
    void databaseConsoleIsNotPublic() throws Exception {
        mvc.perform(get("/h2-console/").with(httpBasic("student", "ExamPassword123!")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void tagCrudRemovesAssociationsWithoutDeletingDocuments() throws Exception {
        var folder = folders.createFolder(new FolderRequest("Tagged", null));
        var document = documents.createDocument(folder.id(), new DocumentRequest("Receipt", null, DocumentType.RECEIPT, null));
        var tag = tags.createTag(new TagRequest("tax", "#FF5733"));
        documents.assignTags(document.id(), Set.of(tag.id()));
        mvc.perform(get("/api/tags/" + tag.id())).andExpect(status().isOk());
        mvc.perform(put("/api/tags/" + tag.id()).with(httpBasic("student", "ExamPassword123!"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"updated\",\"color\":\"#123456\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("updated"));
        mvc.perform(delete("/api/tags/" + tag.id()).with(httpBasic("student", "ExamPassword123!")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/tags/" + tag.id())).andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/" + document.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.tags").isEmpty());
        // Flush and clear the persistence context to verify the join table in the database, too.
        entityManager.flush();
        entityManager.clear();
        assertThat(documents.getDocumentById(document.id()).tags()).isEmpty();
    }

    @Autowired jakarta.persistence.EntityManager entityManager;

    @Test
    void jsonUploadPersistsDecodedBytesAndRejectsInvalidBase64() throws Exception {
        var folder = folders.createFolder(new FolderRequest("Uploads", null));
        var document = documents.createDocument(folder.id(), new DocumentRequest("File", null, DocumentType.OTHER, null));
        String url = "/api/documents/" + document.id() + "/file";
        mvc.perform(post(url).with(httpBasic("student", "ExamPassword123!"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"filename\":\"sample.txt\",\"contentBase64\":\"SGVsbG8=\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.filePath").exists());
        Path stored = Path.of(documents.getDocumentById(document.id()).filePath());
        try {
            assertThat(Files.readString(stored)).isEqualTo("Hello");
        } finally {
            Files.deleteIfExists(stored);
        }
        mvc.perform(post(url).with(httpBasic("student", "ExamPassword123!"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"filename\":\"sample.txt\",\"contentBase64\":\"!!!\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }
}
