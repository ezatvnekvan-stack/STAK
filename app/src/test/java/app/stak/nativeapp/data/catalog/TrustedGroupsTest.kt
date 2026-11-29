package app.stak.nativeapp.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedGroupsTest {
    @Test fun remuxTierOneGroupIsKnown() {
        assertEquals(TrashGroup(GroupCategory.REMUX, 1), trashGroup("FraMeSToR"))
    }

    @Test fun categoryDecidesWhichTierApplies() {
        // NTb is Remux tier 3, HD Blu-ray tier 2 and WEB tier 1 in the same guides.
        assertEquals(3, trashTier("NTb", GroupCategory.REMUX))
        assertEquals(2, trashTier("NTb", GroupCategory.HD_BLURAY))
        assertEquals(1, trashTier("NTb", GroupCategory.WEB))
    }

    @Test fun lqGroupsAreListedAsUnwanted() {
        assertTrue(isTrashLq("YIFY"))
        assertTrue(isTrashLq("BTM"))
        assertTrue(isTrashLq("GalaxyRG"))
        assertNull(trashGroup("BTM"))
    }

    @Test fun unknownGroupsStayUnknown() {
        assertNull(trashGroup("NotARealGroup"))
        assertFalse(isTrashLq("NotARealGroup"))
    }
}
