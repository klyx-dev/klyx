package com.klyx.runtime.document

import com.klyx.core.io.FileRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ReadOnlyDocumentsTest : FunSpec({
    val session = FileRef("/app/files/session.json")

    test("the app session file is protected through equivalent paths") {
        isWorkspaceSessionFile(session, session) shouldBe true
        isWorkspaceSessionFile(FileRef("/app/files/../files/session.json"), session) shouldBe true
        isWorkspaceSessionFile(FileRef("/app/files/./session.json"), session) shouldBe true
    }

    test("other session files and app settings stay editable") {
        isWorkspaceSessionFile(FileRef("/projects/example/session.json"), session) shouldBe false
        isWorkspaceSessionFile(FileRef("/app/files/settings.json"), session) shouldBe false
        isWorkspaceSessionFile(FileRef("/app/files/session.json.backup"), session) shouldBe false
    }
})
