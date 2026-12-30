package com.offlineai.app.engine.agent

enum class OfflineAgentType(
    val sourceTypeKey: String,
    val titleFa: String,
    val subtitleFa: String,
    val stepTitles: List<String>
) {
    NOTE_AGENT(
        sourceTypeKey = "AGENT_NOTE",
        titleFa = "ایجنت یادداشت",
        subtitleFa = "صدا می‌گیرد و متن کامل، خلاصه، چک‌لیست کارها و زمان‌های گفته‌شده را جدا تحویل می‌دهد",
        stepTitles = listOf(
            "تبدیل گفتار به متن کامل",
            "تولید خلاصه کلیدی",
            "استخراج کارهای لازم (چک‌لیست)",
            "استخراج زمان‌ها و تاریخ‌های گفته‌شده"
        )
    ),
    TEXT_AGENT(
        sourceTypeKey = "AGENT_TEXT",
        titleFa = "ایجنت متن",
        subtitleFa = "ترجمه، خلاصه و اصلاح نگارشی را پشت سر هم انجام می‌دهد و در سه تب جدا نمایش می‌دهد",
        stepTitles = listOf(
            "ترجمه متن (فارسی ↔ انگلیسی)",
            "خلاصه‌سازی دقیق محتوا",
            "اصلاح نگارشی و روان‌نویسی"
        )
    ),
    FILE_AGENT(
        sourceTypeKey = "AGENT_FILE",
        titleFa = "ایجنت فایل",
        subtitleFa = "فایل صوتی یا ویدیو را می‌گیرد و متن کامل، زیرنویس SRT و خلاصه تحویل می‌دهد",
        stepTitles = listOf(
            "استخراج صدا و تبدیل به متن کامل",
            "تولید فایل زیرنویس زمان‌بندی‌شده SRT",
            "خلاصه‌سازی نکات اصلی فایل"
        )
    ),
    DAILY_AGENT(
        sourceTypeKey = "AGENT_DAILY",
        titleFa = "ایجنت روزانه",
        subtitleFa = "از تاریخچه امروز شما خلاصه روز، کارهای انجام‌شده و کارهای باز می‌سازد",
        stepTitles = listOf(
            "جمع‌آوری تمام تاریخچه امروز روی گوشی",
            "نوشتن خلاصه فعالیت‌های امروز",
            "تفکیک کارهای انجام‌شده و کارهای باز"
        )
    )
}

enum class AgentStepStatus(val labelFa: String) {
    PENDING("در انتظار"),
    RUNNING("در حال اجرا..."),
    DONE("انجام شد"),
    STOPPED("متوقف شد"),
    FAILED("خطا")
}

data class AgentStepItem(
    val index: Int,
    val titleFa: String,
    val status: AgentStepStatus = AgentStepStatus.PENDING,
    val output: String = ""
)

/**
 * Pure state-transition helpers for offline agent step pipelines (covered by unit tests).
 */
object AgentStepTracker {
    fun initialSteps(agentType: OfflineAgentType): List<AgentStepItem> =
        agentType.stepTitles.mapIndexed { idx, title ->
            AgentStepItem(index = idx, titleFa = title, status = AgentStepStatus.PENDING)
        }

    fun markRunning(steps: List<AgentStepItem>, index: Int): List<AgentStepItem> =
        steps.map { if (it.index == index) it.copy(status = AgentStepStatus.RUNNING) else it }

    fun markDone(steps: List<AgentStepItem>, index: Int, output: String): List<AgentStepItem> =
        steps.map { if (it.index == index) it.copy(status = AgentStepStatus.DONE, output = output) else it }

    fun markStoppedFrom(steps: List<AgentStepItem>, index: Int, partialOutput: String = ""): List<AgentStepItem> =
        steps.map { step ->
            when {
                step.index == index -> step.copy(
                    status = AgentStepStatus.STOPPED,
                    output = partialOutput.ifBlank { step.output }
                )
                step.index > index && step.status == AgentStepStatus.PENDING -> step.copy(status = AgentStepStatus.STOPPED)
                else -> step
            }
        }

    fun buildCombinedReport(agentType: OfflineAgentType, steps: List<AgentStepItem>, wasStopped: Boolean): String {
        val sb = StringBuilder()
        sb.append(agentType.titleFa)
        if (wasStopped) sb.append(" (نتیجه ناقص - متوقف‌شده)")
        sb.append("\n\n")
        for (step in steps) {
            if (step.output.isNotBlank()) {
                sb.append("■ ").append(step.titleFa).append('\n')
                sb.append(step.output.trim()).append("\n\n")
            }
        }
        return sb.toString().trim()
    }
}
