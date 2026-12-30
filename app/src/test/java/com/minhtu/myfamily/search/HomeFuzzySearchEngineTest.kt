package com.minhtu.myfamily.search

import com.minhtu.myfamily.config.JsoncUtils
import com.minhtu.myfamily.model.FeatureCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Unit tests for [HomeFuzzySearchEngine] using an independent mock catalog
 * of 30 Vietnamese items (does NOT depend on the app's live FeatureCatalog).
 */
class HomeFuzzySearchEngineTest {

    private val mockItems: List<SearchableItem> = listOf(
        SearchableItem(
            id = "bill_split",
            title = "Chia tiền nhóm",
            subtitle = "Hóa đơn, hệ số và tài trợ",
            keywords = listOf("chia bill", "tính tiền", "nhậu", "cà phê", "trà sữa", "du lịch", "công nợ")
        ),
        SearchableItem(
            id = "expense_tracker",
            title = "Quản lý chi tiêu",
            subtitle = "Theo dõi thu chi hằng tháng",
            keywords = listOf("ngân sách", "tiết kiệm", "ví", "tiền điện", "tiền nước")
        ),
        SearchableItem(
            id = "electricity_water",
            title = "Hóa đơn điện nước",
            subtitle = "Nhắc đóng tiền sinh hoạt định kỳ",
            keywords = listOf("evn", "cáp quang", "internet", "wifi", "tiền nhà")
        ),
        SearchableItem(
            id = "shopping_list",
            title = "Danh sách đi chợ",
            subtitle = "Thực phẩm và đồ dùng cần mua",
            keywords = listOf("siêu thị", "rau củ", "thịt cá", "tạp hóa", "mua sắm")
        ),
        SearchableItem(
            id = "recipe_book",
            title = "Sổ tay nấu ăn",
            subtitle = "Công thức món ngon gia đình",
            keywords = listOf("bếp", "món kho", "món canh", "bữa tối", "thực đơn")
        ),
        SearchableItem(
            id = "meal_planner",
            title = "Lên thực đơn tuần",
            subtitle = "Gợi ý bữa sáng trưa tối cân bằng",
            keywords = listOf("ăn kiêng", "dinh dưỡng", "gia đình", "nấu nướng")
        ),
        SearchableItem(
            id = "notes",
            title = "Ghi chú",
            subtitle = "Lưu nhanh ý tưởng và thông tin",
            keywords = listOf("note", "nháp", "viết", "sổ tay")
        ),
        SearchableItem(
            id = "meeting_notes",
            title = "Ghi chú cuộc họp gia đình",
            subtitle = "Tổng hợp quyết định quan trọng",
            keywords = listOf("bàn bạc", "họp mặt", "kế hoạch")
        ),
        SearchableItem(
            id = "calendar_reminder",
            title = "Lịch nhắc",
            subtitle = "Công việc và sự kiện sắp tới",
            keywords = listOf("hẹn giờ", "báo thức", "deadline", "lịch trình")
        ),
        SearchableItem(
            id = "birthday_reminder",
            title = "Sinh nhật người thân",
            subtitle = "Không bỏ lỡ ngày kỷ niệm",
            keywords = listOf("quà tặng", "chúc mừng", "gia đình", "lịch nhắc")
        ),
        SearchableItem(
            id = "lunar_calendar",
            title = "Lịch âm Việt Nam",
            subtitle = "Tra cứu ngày rằm, mùng một, giỗ chạp",
            keywords = listOf("âm lịch", "tết", "ngày tốt", "giỗ")
        ),
        SearchableItem(
            id = "photo_memories",
            title = "Kỷ niệm gia đình",
            subtitle = "Kho ảnh đáng nhớ theo từng năm",
            keywords = listOf("album", "chụp hình", "video", "tết", "du lịch")
        ),
        SearchableItem(
            id = "trip_planner",
            title = "Kế hoạch du lịch",
            subtitle = "Lịch trình, khách sạn và hành lý",
            keywords = listOf("đà lạt", "phú quốc", "vé máy bay", "đi chơi", "chia tiền")
        ),
        SearchableItem(
            id = "health_log",
            title = "Sức khỏe",
            subtitle = "Theo dõi chỉ số và khám định kỳ",
            keywords = listOf("bác sĩ", "bệnh viện", "huyết áp", "tiêm chủng")
        ),
        SearchableItem(
            id = "medicine_schedule",
            title = "Lịch uống thuốc",
            subtitle = "Nhắc liều dùng mỗi ngày cho ba mẹ",
            keywords = listOf("sức khỏe", "toa thuốc", "bệnh", "nhà thuốc", "vitamin")
        ),
        SearchableItem(
            id = "exercise_log",
            title = "Tập luyện thể thao",
            subtitle = "Đi bộ, chạy bộ và giãn cơ",
            keywords = listOf("gym", "yoga", "sức khỏe", "đạp xe")
        ),
        SearchableItem(
            id = "water_tracker",
            title = "Nhắc uống nước",
            subtitle = "Đủ nước mỗi ngày cho cơ thể khỏe",
            keywords = listOf("thói quen", "sức khỏe", "cấp ẩm")
        ),
        SearchableItem(
            id = "contacts",
            title = "Danh bạ gia đình",
            subtitle = "Số điện thoại và địa chỉ người thân",
            keywords = listOf("liên hệ", "gọi điện", "số máy", "bà con")
        ),
        SearchableItem(
            id = "emergency_numbers",
            title = "Số điện thoại khẩn cấp",
            subtitle = "Cứu thương, công an, cứu hỏa 113 114 115",
            keywords = listOf("sos", "cấp cứu", "điện lực", "liên hệ")
        ),
        SearchableItem(
            id = "debt_book",
            title = "Sổ công nợ",
            subtitle = "Ghi nhận vay mượn và đã trả",
            keywords = listOf("nợ nần", "cho vay", "trả tiền", "tiền bạc")
        ),
        SearchableItem(
            id = "savings_goal",
            title = "Mục tiêu tiết kiệm",
            subtitle = "Tích lũy quỹ dự phòng và mua sắm lớn",
            keywords = listOf("gửi ngân hàng", "lãi suất", "quỹ khẩn cấp", "mua nhà")
        ),
        SearchableItem(
            id = "warranty_docs",
            title = "Giấy tờ bảo hành",
            subtitle = "Lưu hóa đơn điện máy và hạn bảo hành",
            keywords = listOf("tủ lạnh", "máy giặt", "tivi", "sửa chữa", "phiếu bảo hành")
        ),
        SearchableItem(
            id = "home_maintenance",
            title = "Bảo trì nhà cửa",
            subtitle = "Lịch vệ sinh máy lạnh và kiểm tra đường ống",
            keywords = listOf("thợ điện", "sửa nhà", "điều hòa", "định kỳ")
        ),
        SearchableItem(
            id = "pet_care",
            title = "Chăm sóc thú cưng",
            subtitle = "Lịch tiêm phòng và ăn uống cho chó mèo",
            keywords = listOf("boss", "cún", "mèo", "thú y", "hạt")
        ),
        SearchableItem(
            id = "plant_care",
            title = "Chăm sóc cây cảnh",
            subtitle = "Tưới nước và bón phân đúng ngày",
            keywords = listOf("ban công", "vườn", "tưới cây", "hoa")
        ),
        SearchableItem(
            id = "study_schedule",
            title = "Thời khóa biểu học tập",
            subtitle = "Lịch học chính khóa và học thêm của bé",
            keywords = listOf("trường", "bài tập", "ôn thi", "tiếng anh")
        ),
        SearchableItem(
            id = "school_fees",
            title = "Học phí và đóng góp",
            subtitle = "Theo dõi khoản thu ở trường học",
            keywords = listOf("học kỳ", "xe đưa đón", "bán trú", "đồng phục")
        ),
        SearchableItem(
            id = "vehicle_docs",
            title = "Đăng kiểm và bảo dưỡng xe",
            subtitle = "Nhắc thay nhớt, gia hạn bảo hiểm xe máy ô tô",
            keywords = listOf("rửa xe", "sửa xe", "thay dầu", "giấy phép lái xe")
        ),
        SearchableItem(
            id = "wifi_passwords",
            title = "Mật khẩu gia đình",
            subtitle = "Lưu thông tin wifi, tài khoản dùng chung an toàn",
            keywords = listOf("password", "mã khóa", "router", "tài khoản")
        ),
        SearchableItem(
            id = "pdf_reports",
            title = "Báo cáo tổng hợp PDF",
            subtitle = "Xuất tệp chia sẻ qua Zalo hoặc email",
            keywords = listOf("in ấn", "tài liệu", "xuất file", "gửi báo cáo")
        )
    )

    private fun topId(query: String, config: SearchConfig = DefaultSearchConfig.INSTANCE): String? {
        return HomeFuzzySearchEngine.search(mockItems, query, config).firstOrNull()?.id
    }

    // --- Normalization tests ---

    @Test
    fun normalize_stripsVietnameseDiacriticsAndDStroke() {
        assertEquals(
            "chia tien nhom va hoa don dien nuoc",
            HomeFuzzySearchEngine.normalize("Chia tiền nhóm và Hóa đơn ĐIỆN nước")
        )
    }

    @Test
    fun normalize_stripsSpecialCharactersAndNormalizesSpaces() {
        assertEquals(
            "chia tien nhom 2026",
            HomeFuzzySearchEngine.normalize("   !!!Chia@@tiền#nhóm$$$   2026...   ")
        )
        assertEquals(
            "suc khoe gia dinh",
            HomeFuzzySearchEngine.normalize("\t\nSức-khỏe_gia/đình*&^%\n ")
        )
    }

    @Test
    fun normalize_symbolsOnlyReturnsEmpty() {
        assertEquals("", HomeFuzzySearchEngine.normalize("!!! @@@ ### --- ***"))
    }

    // --- Blank / edge queries ---

    @Test
    fun search_blankOrWhitespaceOrSymbolsOnlyReturnsAllInOriginalOrder() {
        assertEquals(mockItems, HomeFuzzySearchEngine.search(mockItems, ""))
        assertEquals(mockItems, HomeFuzzySearchEngine.search(mockItems, "    "))
        assertEquals(mockItems, HomeFuzzySearchEngine.search(mockItems, "!@#$%^&*()"))
    }

    @Test
    fun search_unrelatedGibberishReturnsEmpty() {
        val result = HomeFuzzySearchEngine.search(mockItems, "zzzzqqqqxxxx")
        assertTrue(result.isEmpty())
    }

    // --- Top-1 priority tests (exact, diacritic-insensitive, special chars) ---

    @Test
    fun top1_exactTitleWithoutDiacritics() {
        assertEquals("bill_split", topId("chia tien nhom"))
        assertEquals("expense_tracker", topId("quan ly chi tieu"))
        assertEquals("electricity_water", topId("hoa don dien nuoc"))
        assertEquals("shopping_list", topId("danh sach di cho"))
        assertEquals("lunar_calendar", topId("lich am viet nam"))
        assertEquals("debt_book", topId("so cong no"))
        assertEquals("pet_care", topId("cham soc thu cung"))
        assertEquals("plant_care", topId("cham soc cay canh"))
        assertEquals("wifi_passwords", topId("mat khau gia dinh"))
    }

    @Test
    fun top1_withSpecialCharactersAndExtraSpaces() {
        assertEquals("bill_split", topId("   Chia!!   tiền@@  nhóm???   "))
        assertEquals("electricity_water", topId("###hóa-đơn   điện...nước!!!"))
        assertEquals("medicine_schedule", topId("  lịch / uống   *thuốc*  "))
        assertEquals("emergency_numbers", topId("số điện thoại,   khẩn cấp!!!"))
    }

    @Test
    fun top1_shorterExactTitleBeatsLongerCompoundTitle() {
        // "Ghi chú" must outrank "Ghi chú cuộc họp gia đình"
        assertEquals("notes", topId("ghi chu"))
        // Specific compound query must flip top-1 to the compound item
        assertEquals("meeting_notes", topId("ghi chu cuoc hop"))
    }

    @Test
    fun top1_titlePriorityBeatsKeywordAndSubtitle() {
        // "sức khỏe" appears in title of health_log, and only as keyword in medicine/exercise/water
        assertEquals("health_log", topId("suc khoe"))
        // "lịch nhắc" appears in title of calendar_reminder, and only as keyword in birthday_reminder
        assertEquals("calendar_reminder", topId("lich nhac"))
        // "chia tiền" appears in title of bill_split, and only as keyword in trip_planner
        assertEquals("bill_split", topId("chia tien"))
        // "công nợ" appears in title of debt_book, and only as keyword in bill_split
        assertEquals("debt_book", topId("cong no"))
        // "gia đình" in contacts vs meeting_notes etc.: exact prefix "danh bạ" wins contacts
        assertEquals("contacts", topId("danh ba"))
    }

    @Test
    fun top1_multiWordOutOfOrderStillFindsRightItem() {
        assertEquals("bill_split", topId("nhom tien chia"))
        assertEquals("electricity_water", topId("nuoc dien hoa don"))
        assertEquals("vehicle_docs", topId("xe bao duong dang kiem"))
        assertEquals("recipe_book", topId("nau an so tay"))
    }

    // --- Fuzzy typo tolerance tests ---

    @Test
    fun top1_handlesSingleTypoAndTransposition() {
        // adjacent transposition: "tine" -> "tien"
        assertEquals("bill_split", topId("chia tine nhom"))
        // transposition: "lcih" -> "lich", missing char: "nhc" / "nhac"
        assertEquals("calendar_reminder", topId("lcih nhac"))
        // typo in "khoe" -> "khoa", "suc" -> "suck"
        assertEquals("health_log", topId("suc khoee"))
        // missing char & substitution
        assertEquals("expense_tracker", topId("quan ly chi tue"))
        assertEquals("shopping_list", topId("danh sch di cho"))
        assertEquals("medicine_schedule", topId("lcih uong thuoc"))
        assertEquals("pet_care", topId("cham soc thu cug"))
        assertEquals("warranty_docs", topId("giay to bao hnh"))
    }

    @Test
    fun top1_handlesTwoCharTypoOnLongWords() {
        assertEquals("savings_goal", topId("muc tieu tiet kiemm"))
        assertEquals("home_maintenance", topId("bao tri nha cuaa"))
        assertEquals("study_schedule", topId("thoi khoa bieu hoc tpa"))
    }

    // --- Secondary keyword search tests ---

    @Test
    fun top1_matchesByKeywordsArray() {
        // None of these words exist in title or subtitle
        assertEquals("bill_split", topId("tra sua"))
        assertEquals("bill_split", topId("ca phe"))
        assertEquals("bill_split", topId("nhau"))
        assertEquals("electricity_water", topId("evn"))
        assertEquals("electricity_water", topId("cap quang"))
        assertEquals("trip_planner", topId("da lat"))
        assertEquals("trip_planner", topId("phu quoc"))
        assertEquals("pet_care", topId("thu y"))
        assertEquals("vehicle_docs", topId("thay dau"))
        assertEquals("warranty_docs", topId("may giat"))
        assertEquals("emergency_numbers", topId("sos"))
        assertEquals("study_schedule", topId("tieng anh"))
        assertEquals("school_fees", topId("dong phuc"))
        assertEquals("wifi_passwords", topId("router"))
        assertEquals("pdf_reports", topId("in an"))
    }

    @Test
    fun top1_matchesFuzzyKeywords() {
        assertEquals("bill_split", topId("trasua"))
        assertEquals("trip_planner", topId("dalat"))
        assertEquals("warranty_docs", topId("tu lnh"))
        assertEquals("shopping_list", topId("sieu thj"))
    }

    // --- Acronym search tests ---

    @Test
    fun top1_matchesVietnameseAcronym() {
        assertEquals("bill_split", topId("ctn"))
        assertEquals("expense_tracker", topId("qlct"))
        assertEquals("electricity_water", topId("hddn"))
        assertEquals("shopping_list", topId("dsdc"))
        assertEquals("lunar_calendar", topId("lavn"))
    }

    // --- Subtitle search tests ---

    @Test
    fun top1_matchesBySubtitleWhenTitleAndKeywordsDiffer() {
        assertEquals("emergency_numbers", topId("113 114 115"))
        assertEquals("pdf_reports", topId("zalo"))
        assertEquals("home_maintenance", topId("duong ong"))
        assertEquals("water_tracker", topId("co the khoe"))
    }

    // --- External config customization test ---

    @Test
    fun customSearchConfig_disablingAcronymRemovesAcronymBoost() {
        val noAcronymConfig = DefaultSearchConfig.INSTANCE.copy(enableAcronymMatch = false)
        val results = HomeFuzzySearchEngine.search(mockItems, "qlct", noAcronymConfig)
        assertTrue(results.isEmpty())
    }

    @Test
    fun customSearchConfig_keywordPriorityCanOverrideTitlePriority() {
        val keywordHeavyConfig = DefaultSearchConfig.INSTANCE.copy(
            titleExactMatchScore = 10.0,
            titlePrefixMatchScore = 10.0,
            titlePhraseContainsScore = 10.0,
            titleTokenExactScore = 5.0,
            titleTokenPrefixScore = 3.0,
            titleTokenContainsScore = 2.0,
            allTokensInTitleBonus = 0.0,
            keywordExactMatchScore = 150.0,
            keywordTokenExactScore = 60.0
        )
        // With keywordHeavyConfig, trip_planner (has "chia tiền" as exact keyword) outranks bill_split
        assertEquals("trip_planner", topId("chia tien", keywordHeavyConfig))
    }

    // --- Distance sanity test ---

    @Test
    fun damerauLevenshteinDistance_handlesTranspositionAsCostOne() {
        assertEquals(0, HomeFuzzySearchEngine.damerauLevenshteinDistance("tien", "tien"))
        assertEquals(1, HomeFuzzySearchEngine.damerauLevenshteinDistance("tine", "tien"))
        assertEquals(1, HomeFuzzySearchEngine.damerauLevenshteinDistance("lich", "lcih"))
        assertEquals(1, HomeFuzzySearchEngine.damerauLevenshteinDistance("nhac", "nhc"))
        assertEquals(2, HomeFuzzySearchEngine.damerauLevenshteinDistance("khoe", "koeh"))
    }

    // --- Real JSONC config file validation tests ---

    @Test
    fun jsoncStripComments_removesCommentsAndPreservesStrings() {
        val sample = """
            // top comment
            {
              "url": "https://example.com//path", /* inline block */
              "regex": "[^a-z0-9\\s]", // trailing comment
              "star": "a /* not comment */ b"
            }
        """.trimIndent()
        val stripped = JsoncUtils.stripComments(sample)
        val obj = org.json.JSONObject(stripped)
        assertEquals("https://example.com//path", obj.getString("url"))
        assertEquals("[^a-z0-9\\s]", obj.getString("regex"))
        assertEquals("a /* not comment */ b", obj.getString("star"))
    }

    @Test
    fun realSearchConfigJsonc_parsesCleanly() {
        val file = File("src/main/assets/config/search_config.jsonc")
        assertTrue("Expected ${file.path} to exist", file.exists())
        val parsed = SearchConfigLoader.fromJson(file.readText(Charsets.UTF_8))
        assertEquals(DefaultSearchConfig.INSTANCE, parsed)
    }

    @Test
    fun realMenuItemsConfigJsonc_parsesCleanlyWithKeywords() {
        val file = File("src/main/assets/config/menu_items_config.jsonc")
        assertTrue("Expected ${file.path} to exist", file.exists())
        val parsed = FeatureCatalog.parseJson(file.readText(Charsets.UTF_8))
        assertTrue(parsed.isNotEmpty())
        val billSplit = parsed.first { it.id == FeatureCatalog.ID_BILL_SPLIT }
        assertTrue(billSplit.keywords.isNotEmpty())
    }
}
