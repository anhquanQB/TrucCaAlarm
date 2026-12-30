package com.trucca.alarm.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.trucca.alarm.model.DaySchedule
import com.trucca.alarm.model.RolePersonnelEntry

data class PendingImportDraft(
    val sourceLabel: String,
    val year: Int,
    val month: Int,
    val schedules: List<DaySchedule>,
    val kipMembers: Map<String, String>,
    val otherRolesByKip: Map<String, List<RolePersonnelEntry>>,
    val summaryText: String,
    val hasBackupForMonth: Boolean = false
)

@Composable
fun ImportConfirmDialog(
    draft: PendingImportDraft,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onRestoreBackup: (() -> Unit)? = null
) {
    val otherRoleCount = draft.otherRolesByKip.values.sumOf { it.size }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xác nhận nhập lịch tháng %02d/%04d".format(draft.month, draft.year)) },
        text = {
            Text(
                buildString {
                    appendLine("Nguồn: ${draft.sourceLabel}")
                    appendLine("Số ngày trực: ${draft.schedules.size}")
                    appendLine("Nhân sự kíp: ${draft.kipMembers.size} kíp")
                    appendLine("Chức danh khác: $otherRoleCount mục")
                    append(
                        "Hành động này sẽ ghi đè lịch hiện có của tháng %02d/%04d (tự lưu bản sao lưu gần nhất để khôi phục nếu cần)."
                            .format(draft.month, draft.year)
                    )
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Xác nhận nhập")
            }
        },
        dismissButton = {
            if (draft.hasBackupForMonth && onRestoreBackup != null) {
                TextButton(onClick = onRestoreBackup) {
                    Text("Khôi phục bản cũ")
                }
            }
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
