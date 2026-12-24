package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.DebtValidator
import com.example.stock.core.domain.debt.InterestMethod
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PrincipalChange
import com.example.stock.core.domain.debt.RateChange
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeInputParser
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** 對話框裡的文字欄位（2026-12-18）。存檔時用 [parse] 轉成 DebtRecord，格式不對丟 HedgeInputException */
@Serializable
data class DebtForm(
    val type: DebtType,
    /** 貸款的名稱；質押用公司名稱，不用填 */
    val name: String = "",
    val principalText: String = "",
    val rateText: String = "",
    val startDate: LocalDate,
    val termText: String = "",
    val paymentText: String = "",
    val symbolText: String = "",
    val sharesText: String = "",
    val note: String = "",
    /** 利率調整（已經檢查過的），照生效日排（2026-12-20） */
    val rateChanges: List<RateChange> = emptyList(),
    /** 貸款的剩餘本金、質押的未付利息校正（已經檢查過的），照日期排（2026-12-22） */
    val balanceCorrections: List<BalanceCorrection> = emptyList(),
    /** 貸款利息算法（2026-12-22） */
    val interestMethod: InterestMethod = InterestMethod.MONTHLY,
    /** 正在填、還沒按「加入」的利率調整；存檔時一起加入（2026-12-23） */
    val rateChangeDraft: RateChangeForm? = null,
    /** 正在填、還沒按「加入」的剩餘本金校正；存檔時一起加入（2026-12-23） */
    val correctionDraft: CorrectionForm? = null,
    /** 質押選的公司（2026-12-23） */
    val companyId: Long? = null,
    /** 質押只補擔保品、沒有借款（2026-12-24）；借款金額和年利率不用填 */
    val collateralOnly: Boolean = false,
    /** 質押還款、再借的紀錄（2026-12-24） */
    val principalChanges: List<PrincipalChange> = emptyList(),
    /** 修改質押時原本存的借款金額；新增時 null */
    val savedPrincipal: Long? = null,
    /** 這次改借款金額是更正填錯的，不是還款或再借 */
    val principalIsFix: Boolean = false,
    /** 還款或再借從哪天起；沒選過就是今天 */
    val principalChangeDate: LocalDate? = null
) {
    /** 換種類：校正的意思不一樣（貸款是剩餘本金、質押是未付利息），所以清掉 */
    fun withType(type: DebtType): DebtForm =
        if (type == this.type) this else copy(type = type, balanceCorrections = emptyList(), correctionDraft = null)

    /** 修改質押時借款金額和原本存的不一樣，要問是還款／再借、還是更正 */
    val principalEdited: Boolean
        get() = type == DebtType.PLEDGE && savedPrincipal != null && enteredPrincipal()?.let { it != savedPrincipal } == true

    /** 質押有借款、或以前借過：要看利率調整和未付利息校正 */
    val hasPledgeInterest: Boolean
        get() = type == DebtType.PLEDGE && (!collateralOnly || principalChanges.isNotEmpty() || (savedPrincipal ?: 0L) > 0L)

    private fun enteredPrincipal(): Long? = if (collateralOnly) 0L else principalText.trim().replace(",", "").toLongOrNull()

    /** 切換「有借款／只補擔保品」；改成有借款時，年利率空的就帶入公司的預設 */
    fun withCollateralOnly(collateralOnly: Boolean, company: PledgeCompany?): DebtForm = copy(
        collateralOnly = collateralOnly,
        rateText = if (!collateralOnly && rateText.isBlank()) company?.defaultRateText.orEmpty() else rateText
    )

    /**
     * 選了質押公司。新增時年利率還沒自己填過（空的、或還是上一家帶進來的）就換成這家的預設；
     * 自己填過的不動。修改舊紀錄（[isNew] = false）時利率一律不動。
     */
    fun withCompany(company: PledgeCompany, previous: PledgeCompany?, isNew: Boolean): DebtForm {
        val rateUntouched = rateText.isBlank() || rateText == previous?.defaultRateText
        return copy(
            companyId = company.id,
            rateText = if (isNew && rateUntouched) company.defaultRateText else rateText
        )
    }

    /** 還沒按「加入」的先不算（預覽用：填到一半時照已經加入的算） */
    fun withoutDrafts(): DebtForm = copy(rateChangeDraft = null, correctionDraft = null)

    /**
     * 只讀這個種類用得到的欄位；切換種類時另一種的欄位留著也不影響。
     * 填了還沒按「加入」的利率調整、本金校正也會算進去；格式不對一樣丟 HedgeInputException，不會默默丟掉。
     *
     * @param today 質押改借款金額時，記成從今天（或選的日子）起還款／再借
     */
    fun parse(id: Long = 0L, today: LocalDate = startDate): DebtRecord {
        val isPledge = type == DebtType.PLEDGE
        val principal = if (isPledge && collateralOnly) {
            0L
        } else {
            HedgeInputParser.wholeNumber(principalText, if (isPledge) "借款金額" else "本金")
        }
        val changes = if (isPledge) principalChangesWithEdit(principal, today) else emptyList()
        // 借款填 0 和選「只補擔保品」一樣；從來沒借過就不看年利率，借過的要留著算之前的利息
        val neverBorrowed = isPledge && principal == 0L && changes.isEmpty()
        return DebtRecord(
            id = id,
            type = type,
            name = if (isPledge) "" else name,
            principal = principal,
            annualRatePpm = if (neverBorrowed) 0L else HedgeInputParser.percentToPpm(rateText, "年利率"),
            startDate = startDate,
            termMonths = if (isPledge) null else optional(termText, "期數")?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(),
            monthlyPayment = if (isPledge) null else optional(paymentText, "月付金"),
            pledgedSymbol = if (isPledge) symbolText.trim().takeIf { it.isNotEmpty() } else null,
            pledgedShares = if (isPledge) optional(sharesText, "質押股數") else null,
            note = note,
            rateChanges = if (neverBorrowed) emptyList() else rateChangesWithDraft(),
            balanceCorrections = if (neverBorrowed) emptyList() else correctionsWithDraft(),
            interestMethod = if (isPledge) InterestMethod.MONTHLY else interestMethod,
            pledgeCompanyId = if (isPledge) companyId else null,
            principalChanges = changes
        )
    }

    /** 借款金額改了而且不是更正：多記一筆，那天之前照原本的金額算利息 */
    private fun principalChangesWithEdit(principal: Long, today: LocalDate): List<PrincipalChange> {
        val before = savedPrincipal
        if (before == null || before == principal || principalIsFix) return principalChanges
        // 借款日還沒到，還沒有利息：直接改成新的金額就好
        if (today < startDate) return principalChanges
        val date = principalChangeDate ?: today
        if (date > today) throw HedgeInputException("還款或再借的日期不能在今天之後，到那天再改")
        val last = principalChanges.maxByOrNull { it.date }
        if (last != null && date < last.date) throw HedgeInputException("還款或再借的日期不能早於上一次（${last.date}）")
        // 同一天改第二次：那天之前的金額已經記過了
        return if (last?.date == date) principalChanges else principalChanges + PrincipalChange(date, before)
    }

    private fun rateChangesWithDraft(): List<RateChange> {
        val draft = rateChangeDraft?.takeUnless { it.isBlank } ?: return rateChanges
        return rateChanges.withRateChange(draft.parse(startDate))
    }

    private fun correctionsWithDraft(): List<BalanceCorrection> {
        val draft = correctionDraft?.takeUnless { it.isBlank } ?: return balanceCorrections
        return balanceCorrections.withCorrection(draft.parse(startDate, type))
    }

    private fun optional(text: String, label: String): Long? =
        if (text.isBlank()) null else HedgeInputParser.wholeNumber(text, label)

    companion object {
        fun empty(type: DebtType, today: LocalDate) = DebtForm(type = type, startDate = today)

        /** 在這家公司下面新增質押：公司選好、帶入預設年利率 */
        fun emptyPledge(company: PledgeCompany, today: LocalDate) =
            empty(DebtType.PLEDGE, today).withCompany(company, previous = null, isNew = true)

        fun from(record: DebtRecord) = DebtForm(
            type = record.type,
            name = record.name,
            principalText = if (record.isCollateralOnly) "" else record.principal.toString(),
            rateText = if (record.isCollateralOnly && record.principalChanges.isEmpty()) "" else HedgeFormat.ppmAsPercent(record.annualRatePpm),
            startDate = record.startDate,
            termText = record.termMonths?.toString().orEmpty(),
            paymentText = record.monthlyPayment?.toString().orEmpty(),
            symbolText = record.pledgedSymbol.orEmpty(),
            sharesText = record.pledgedShares?.toString().orEmpty(),
            note = record.note,
            rateChanges = record.rateChanges,
            balanceCorrections = record.balanceCorrections,
            interestMethod = record.interestMethod,
            companyId = record.pledgeCompanyId,
            collateralOnly = record.isCollateralOnly,
            principalChanges = record.principalChanges,
            savedPrincipal = record.principal.takeIf { record.type == DebtType.PLEDGE }
        )
    }
}

/** 新增一次利率調整時的文字欄位（2026-12-20）。格式不對或不合理時 [parse] 丟 HedgeInputException */
@Serializable
data class RateChangeForm(
    val effectiveDate: LocalDate,
    val rateText: String = "",
    val paymentText: String = ""
) {
    /** 打開了但還沒填任何數字 */
    val isBlank: Boolean get() = rateText.isBlank() && paymentText.isBlank()

    fun parse(startDate: LocalDate): RateChange {
        val change = RateChange(
            effectiveDate = effectiveDate,
            annualRatePpm = HedgeInputParser.percentToPpm(rateText, "新的年利率"),
            monthlyPayment = if (paymentText.isBlank()) null else HedgeInputParser.wholeNumber(paymentText, "調整後的月付金")
        )
        DebtValidator.checkRateChange(change, startDate)
        return change
    }
}

/** 加入一筆利率調整：同一天已經有的換成新的，照生效日排 */
fun List<RateChange>.withRateChange(change: RateChange): List<RateChange> =
    (filterNot { it.effectiveDate == change.effectiveDate } + change).sortedBy { it.effectiveDate }


/** 新增一次剩餘本金校正時的文字欄位（2026-12-22）。格式不對或不合理時 [parse] 丟 HedgeInputException */
@Serializable
data class CorrectionForm(
    val date: LocalDate,
    val balanceText: String = ""
) {
    /** 打開了但還沒填金額 */
    val isBlank: Boolean get() = balanceText.isBlank()

    fun parse(startDate: LocalDate, type: DebtType = DebtType.LOAN): BalanceCorrection {
        val correction = BalanceCorrection(
            date = date,
            balance = HedgeInputParser.wholeNumber(balanceText, if (type == DebtType.PLEDGE) "未付利息" else "剩餘本金")
        )
        DebtValidator.checkCorrection(correction, startDate)
        return correction
    }
}

/** 加入一筆剩餘本金校正：同一天已經有的換成新的，照日期排 */
fun List<BalanceCorrection>.withCorrection(correction: BalanceCorrection): List<BalanceCorrection> =
    (filterNot { it.date == correction.date } + correction).sortedBy { it.date }
