/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti

internal object StartupWarmPolicy {
    fun allowed(visible: Boolean, dataBlocked: Boolean, metered: Boolean, eligiblePower: Boolean): Boolean =
        visible && !dataBlocked && !metered && eligiblePower
}
