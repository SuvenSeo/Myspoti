/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupWarmPolicyTest {
    @Test fun onlyWarmsWhileVisibleUnmeteredOnlineAndOnEligiblePower() {
        assertTrue(StartupWarmPolicy.allowed(visible = true, dataBlocked = false, metered = false, eligiblePower = true))
        assertFalse(StartupWarmPolicy.allowed(visible = false, dataBlocked = false, metered = false, eligiblePower = true))
        assertFalse(StartupWarmPolicy.allowed(visible = true, dataBlocked = true, metered = false, eligiblePower = true))
        assertFalse(StartupWarmPolicy.allowed(visible = true, dataBlocked = false, metered = true, eligiblePower = true))
        assertFalse(StartupWarmPolicy.allowed(visible = true, dataBlocked = false, metered = false, eligiblePower = false))
    }
}
