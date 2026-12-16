package app.tuloka.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LokaPolicyTest {

    @Test
    fun `a viewer only sees files`(): Unit {
        val policy = LokaPolicy()

        assertTrue(policy.allows(LokaRole.VIEWER, LokaPermission.VIEW_FILES))
        assertFalse(policy.allows(LokaRole.VIEWER, LokaPermission.UPLOAD))
        assertFalse(policy.allows(LokaRole.VIEWER, LokaPermission.DELETE))
    }

    @Test
    fun `the owner keeps every right even if the stored policy says otherwise`() {
        val stripped = LokaPolicy(
            LokaPolicy.defaults() + (LokaRole.OWNER to setOf(LokaPermission.VIEW_FILES))
        )

        assertTrue(stripped.allows(LokaRole.OWNER, LokaPermission.DELETE))
        assertEquals(LokaPermission.entries.toSet(), stripped.permissionsOf(LokaRole.OWNER))
    }

    @Test
    fun `an admin can take a right away from members but not from the owner`() {
        val policy = LokaPolicy(
            LokaPolicy.defaults() + (
                LokaRole.MEMBER to (
                    LokaPolicy.defaults()[LokaRole.MEMBER].orEmpty() - LokaPermission.UPLOAD
                )
            )
        )

        assertFalse(policy.allows(LokaRole.MEMBER, LokaPermission.UPLOAD))
        assertTrue(policy.allows(LokaRole.ADMIN, LokaPermission.UPLOAD))
        assertTrue(policy.allows(LokaRole.OWNER, LokaPermission.UPLOAD))
    }

    @Test
    fun `an admin cannot change the owner or another admin`() {
        assertTrue(LokaRole.ADMIN.canChangeRole(LokaRole.MEMBER))
        assertTrue(LokaRole.ADMIN.canChangeRole(LokaRole.VIEWER))
        assertFalse(LokaRole.ADMIN.canChangeRole(LokaRole.ADMIN))
        assertFalse(LokaRole.ADMIN.canChangeRole(LokaRole.OWNER))
        assertTrue(LokaRole.OWNER.canChangeRole(LokaRole.ADMIN))
        assertFalse(LokaRole.MEMBER.canChangeRole(LokaRole.VIEWER))
    }

    @Test
    fun `a hidden folder hides everything and a read-only folder keeps downloading`() {
        val policy = LokaPolicy()

        assertEquals(
            emptySet<LokaPermission>(),
            effectivePermissions(
                LokaRole.MEMBER,
                policy,
                FolderAccess("f1", 7, FolderAccessLevel.NONE)
            )
        )
        assertEquals(
            FolderAccess.viewOnly,
            effectivePermissions(
                LokaRole.MEMBER,
                policy,
                FolderAccess("f1", 7, FolderAccessLevel.VIEW)
            )
        )
        assertEquals(
            policy.permissionsOf(LokaRole.MEMBER),
            effectivePermissions(
                LokaRole.MEMBER,
                policy,
                FolderAccess("f1", 7, FolderAccessLevel.FULL)
            )
        )
    }

    @Test
    fun `a folder exception cannot hand back a right the role lacks`() {
        val rights = effectivePermissions(
            LokaRole.VIEWER,
            LokaPolicy(),
            FolderAccess("f1", 7, FolderAccessLevel.FULL)
        )

        assertEquals(setOf(LokaPermission.VIEW_FILES), rights)
    }

    @Test
    fun `nobody has rights before a role is known`() {
        val access = LokaAccess.NONE

        assertTrue(access.unknown)
        assertFalse(access.allows(LokaPermission.VIEW_FILES))
    }
}
