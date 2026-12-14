package cn.lazzyy.qingke.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import cn.lazzyy.qingke.data.AppSnapshot
import cn.lazzyy.qingke.data.ResolvedSchool
import cn.lazzyy.qingke.data.resolved

/** 与 AppSnapshot.resolved 的输入保持一致，保活页在同步、加课和调课后也要更新节次。 */
@Composable
internal fun rememberResolvedSchool(snapshot: AppSnapshot): ResolvedSchool = remember(
    snapshot.settings.schoolId,
    snapshot.settings.gzusLoginChannel,
    snapshot.settings.customJwxt,
    snapshot.profile.periodTimes,
    snapshot.settings.periodTimeOverrides,
    snapshot.slots,
    snapshot.settings.customSlots,
    snapshot.settings.courseAdjustments,
) { snapshot.resolved() }
