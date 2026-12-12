package com.example.data

import com.example.model.DifficultyLevel
import com.example.model.ExtractionMode
import com.example.model.QuizQuestion
import com.example.model.SourceType
import com.example.model.StudyDeck
import com.example.model.StudyModule

object StarterDeckRepository {
    fun buildStarterDecks(userId: String): List<StudyDeck> = listOf(
        StudyDeck(
            userId = userId,
            title = "Tiếng Anh Giao Tiếp & Công Việc",
            subject = "Tiếng Anh",
            extractionMode = ExtractionMode.CURATED.wireValue,
            sourceType = SourceType.CURATED.wireValue,
            difficulty = DifficultyLevel.BASIC.wireValue,
            totalQuestions = 10,
            modules = listOf(
                StudyModule(
                    moduleTitle = "Phần 1: Từ vựng nơi làm việc",
                    summary = "5 từ thiết yếu khi trao đổi công việc và họp nhóm.",
                    questions = listOf(
                        QuizQuestion(
                            prompt = "Từ \"Deadline\" có nghĩa là gì?",
                            hintOrPhonetic = "/ˈded.laɪn/",
                            correctAnswer = "Hạn chót hoàn thành",
                            distractors = listOf("Bảng lương tháng", "Cuộc họp đầu tuần", "Bản nháp ý tưởng"),
                            explanation = "Deadline chỉ thời hạn cuối cùng phải nộp hoặc hoàn thành công việc.",
                            speechText = "Deadline"
                        ),
                        QuizQuestion(
                            prompt = "Từ \"Collaborate\" diễn tả hành động nào?",
                            hintOrPhonetic = "/kəˈlæb.ə.reɪt/",
                            correctAnswer = "Hợp tác cùng nhau",
                            distractors = listOf("Từ chối đề nghị", "Trì hoãn kế hoạch", "Kiểm tra lỗi chính tả"),
                            explanation = "Collaborate nghĩa là phối hợp làm việc chung để đạt mục tiêu.",
                            speechText = "Collaborate"
                        ),
                        QuizQuestion(
                            prompt = "Trong email công việc, \"Feedback\" nghĩa là gì?",
                            hintOrPhonetic = "/ˈfiːd.bæk/",
                            correctAnswer = "Ý kiến phản hồi",
                            distractors = listOf("Tài liệu đính kèm", "Lịch nghỉ phép", "Hợp đồng lao động"),
                            explanation = "Feedback là nhận xét hoặc phản hồi giúp cải thiện sản phẩm/công việc.",
                            speechText = "Feedback"
                        ),
                        QuizQuestion(
                            prompt = "\"Agenda\" trong một buổi họp là gì?",
                            hintOrPhonetic = "/əˈdʒen.də/",
                            correctAnswer = "Chương trình, nội dung cuộc họp",
                            distractors = listOf("Biên bản xử phạt", "Thiết bị trình chiếu", "Phòng họp trực tuyến"),
                            explanation = "Agenda là danh sách các đầu mục sẽ được thảo luận trong cuộc họp.",
                            speechText = "Agenda"
                        ),
                        QuizQuestion(
                            prompt = "Từ \"Prioritize\" có nghĩa là gì?",
                            hintOrPhonetic = "/praɪˈɒr.ɪ.taɪz/",
                            correctAnswer = "Sắp xếp theo thứ tự ưu tiên",
                            distractors = listOf("Xóa bỏ dữ liệu cũ", "Ghi chép ngẫu nhiên", "Phân chia lợi nhuận"),
                            explanation = "Prioritize là đặt việc quan trọng lên trước để xử lý trước.",
                            speechText = "Prioritize"
                        )
                    )
                ),
                StudyModule(
                    moduleTitle = "Phần 2: Giao tiếp đời sống hàng ngày",
                    summary = "5 cụm từ và từ vựng dùng thường xuyên khi đi lại, mua sắm.",
                    questions = listOf(
                        QuizQuestion(
                            prompt = "Từ \"Itinerary\" dùng khi đi du lịch nghĩa là gì?",
                            hintOrPhonetic = "/aɪˈtɪn.ər.ər.i/",
                            correctAnswer = "Lịch trình chuyến đi",
                            distractors = listOf("Hành lý ký gửi", "Phiếu giảm giá", "Hộ chiếu cá nhân"),
                            explanation = "Itinerary là kế hoạch chi tiết điểm đến, giờ di chuyển của chuyến đi.",
                            speechText = "Itinerary"
                        ),
                        QuizQuestion(
                            prompt = "Từ \"Receipt\" khi thanh toán ở cửa hàng là gì?",
                            hintOrPhonetic = "/rɪˈsiːt/",
                            correctAnswer = "Hóa đơn biên nhận",
                            distractors = listOf("Tiền thừa trả lại", "Quầy thu ngân", "Túi đựng đồ"),
                            explanation = "Receipt (chú ý âm p câm) là biên lai xác nhận đã thanh toán.",
                            speechText = "Receipt"
                        ),
                        QuizQuestion(
                            prompt = "\"Convenient\" miêu tả điều gì?",
                            hintOrPhonetic = "/kənˈviː.ni.ənt/",
                            correctAnswer = "Thuận tiện, dễ dàng",
                            distractors = listOf("Đắt đỏ, xa xỉ", "Đông đúc, ồn ào", "Phức tạp, rắc rối"),
                            explanation = "Convenient chỉ sự tiện lợi về thời gian, vị trí hoặc cách sử dụng.",
                            speechText = "Convenient"
                        ),
                        QuizQuestion(
                            prompt = "Cụm \"Make up one's mind\" nghĩa là gì?",
                            hintOrPhonetic = "Idiom giao tiếp",
                            correctAnswer = "Đưa ra quyết định",
                            distractors = listOf("Trang điểm nhanh", "Quên mất lời hẹn", "Thay đổi chỗ ngồi"),
                            explanation = "Make up your mind = decide (quyết định chọn một phương án).",
                            speechText = "Make up your mind"
                        ),
                        QuizQuestion(
                            prompt = "Từ \"Recommend\" có nghĩa là gì?",
                            hintOrPhonetic = "/ˌrek.əˈmend/",
                            correctAnswer = "Gợi ý, đề xuất",
                            distractors = listOf("Phàn nàn, khiếu nại", "Từ chối khéo", "Đo lường kích thước"),
                            explanation = "Recommend dùng khi bạn khuyên hoặc giới thiệu một lựa chọn tốt.",
                            speechText = "Recommend"
                        )
                    )
                )
            )
        ),
        StudyDeck(
            userId = userId,
            title = "Sinh Học Tế Bào & Di Truyền",
            subject = "Sinh học",
            extractionMode = ExtractionMode.CURATED.wireValue,
            sourceType = SourceType.CURATED.wireValue,
            difficulty = DifficultyLevel.INTERMEDIATE.wireValue,
            totalQuestions = 6,
            modules = listOf(
                StudyModule(
                    moduleTitle = "Phần 1: Bào quan & Năng lượng",
                    summary = "Các thành phần cốt lõi bên trong tế bào nhân thực.",
                    questions = listOf(
                        QuizQuestion(
                            prompt = "Bào quan nào được ví là \"nhà máy năng lượng\" tạo ATP cho tế bào?",
                            hintOrPhonetic = "Hô hấp hiếu khí",
                            correctAnswer = "Ti thể (Mitochondria)",
                            distractors = listOf("Lưới nội chất", "Bộ máy Golgi", "Lysosome"),
                            explanation = "Ti thể chuyển hóa năng lượng từ chất dinh dưỡng thành ATP.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Bào quan nào chỉ có ở tế bào thực vật và tảo để thực hiện quang hợp?",
                            hintOrPhonetic = "Chứa sắc tố diệp lục",
                            correctAnswer = "Lục lạp",
                            distractors = listOf("Trung thể", "Nhân con", "Peroxisome"),
                            explanation = "Lục lạp chứa chất diệp lục hấp thụ ánh sáng mặt trời tổng hợp chất hữu cơ.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Phân tử nào đóng vai trò trực tiếp tổng hợp chuỗi polypeptide từ mRNA?",
                            hintOrPhonetic = "Quá trình dịch mã",
                            correctAnswer = "Ribosome",
                            distractors = listOf("Không bào", "Màng sinh chất", "Centriole"),
                            explanation = "Ribosome trượt trên mRNA và lắp ghép các axit amin thành protein.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Theo nguyên tắc bổ sung trong ADN, A (Adenine) liên kết với bazơ nào?",
                            hintOrPhonetic = "Cấu trúc xoắn kép",
                            correctAnswer = "T (Thymine)",
                            distractors = listOf("G (Guanine)", "C (Cytosine)", "U (Uracil)"),
                            explanation = "Trong ADN, A liên kết với T bằng 2 liên kết hiđrô; G liên kết với C bằng 3 liên kết.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Ở tế bào nhân thực, quá trình phiên mã tạo mRNA diễn ra chủ yếu ở đâu?",
                            hintOrPhonetic = "Nơi chứa nhiễm sắc thể",
                            correctAnswer = "Trong nhân tế bào",
                            distractors = listOf("Ngoài màng tế bào", "Trong lục lạp", "Trong bộ máy Golgi"),
                            explanation = "ADN nằm trong nhân nên quá trình phiên mã tổng hợp mRNA diễn ra tại nhân.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Cơ chế vận chuyển nước qua màng bán thấm từ nơi thế nước cao đến nơi thấp gọi là gì?",
                            hintOrPhonetic = "Không tiêu tốn ATP",
                            correctAnswer = "Thẩm thấu (Osmosis)",
                            distractors = listOf("Vận chuyển chủ động", "Nhập bào", "Xuất bào"),
                            explanation = "Thẩm thấu là sự khuếch tán thụ động của phân tử nước qua màng chọn lọc.",
                            speechText = ""
                        )
                    )
                )
            )
        ),
        StudyDeck(
            userId = userId,
            title = "Khoa Học Máy Tính & Mạng",
            subject = "Công nghệ",
            extractionMode = ExtractionMode.CURATED.wireValue,
            sourceType = SourceType.CURATED.wireValue,
            difficulty = DifficultyLevel.INTERMEDIATE.wireValue,
            totalQuestions = 5,
            modules = listOf(
                StudyModule(
                    moduleTitle = "Phần 1: Cấu trúc dữ liệu & Web",
                    summary = "Kiến thức nền tảng cho lập trình và phỏng vấn kỹ thuật.",
                    questions = listOf(
                        QuizQuestion(
                            prompt = "Cấu trúc dữ liệu Ngăn xếp (Stack) hoạt động theo nguyên tắc nào?",
                            hintOrPhonetic = "Thêm & lấy ở cùng một đầu",
                            correctAnswer = "LIFO (Vào sau, ra trước)",
                            distractors = listOf("FIFO (Vào trước, ra trước)", "Truy cập ngẫu nhiên O(1) theo khóa", "Sắp xếp nhị phân tăng dần"),
                            explanation = "Stack luôn đẩy (push) và lấy (pop) phần tử ở đỉnh: Last-In, First-Out.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Độ phức tạp thời gian trung bình của thuật toán tìm kiếm nhị phân (Binary Search) là gì?",
                            hintOrPhonetic = "Áp dụng trên mảng đã sắp xếp",
                            correctAnswer = "O(log n)",
                            distractors = listOf("O(n²)", "O(n)", "O(n log n)"),
                            explanation = "Mỗi bước tìm kiếm nhị phân loại bỏ một nửa không gian tìm kiếm nên đạt O(log n).",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Trong HTTP, mã trạng thái 404 biểu thị điều gì?",
                            hintOrPhonetic = "Nhóm lỗi 4xx từ phía client",
                            correctAnswer = "Không tìm thấy tài nguyên (Not Found)",
                            distractors = listOf("Lỗi máy chủ nội bộ", "Chưa xác thực danh tính", "Yêu cầu thành công"),
                            explanation = "404 Not Found cho biết đường dẫn tài nguyên được yêu cầu không tồn tại trên máy chủ.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Trong cơ sở dữ liệu quan hệ (MySQL), Khóa ngoại (Foreign Key) dùng để làm gì?",
                            hintOrPhonetic = "Ràng buộc toàn vẹn dữ liệu",
                            correctAnswer = "Liên kết bản ghi giữa hai bảng",
                            distractors = listOf("Mã hóa mật khẩu người dùng", "Tăng tốc độ nén ảnh", "Xóa toàn bộ bảng tự động"),
                            explanation = "Foreign Key tham chiếu tới Primary Key của bảng khác để đảm bảo tính toàn vẹn tham chiếu.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Giao thức nào mã hóa dữ liệu truyền tải trên Web bằng TLS?",
                            hintOrPhonetic = "Cổng mặc định 443",
                            correctAnswer = "HTTPS",
                            distractors = listOf("FTP", "Telnet", "HTTP thuần"),
                            explanation = "HTTPS bổ sung lớp mã hóa SSL/TLS giúp bảo mật dữ liệu giữa trình duyệt và máy chủ.",
                            speechText = ""
                        )
                    )
                )
            )
        ),
        StudyDeck(
            userId = userId,
            title = "Lịch Sử & Địa Lý Thế Giới",
            subject = "Lịch sử",
            extractionMode = ExtractionMode.CURATED.wireValue,
            sourceType = SourceType.CURATED.wireValue,
            difficulty = DifficultyLevel.BASIC.wireValue,
            totalQuestions = 5,
            modules = listOf(
                StudyModule(
                    moduleTitle = "Phần 1: Các cột mốc nổi bật",
                    summary = "Ôn nhanh những sự kiện và kiến thức lịch sử - địa lý kinh điển.",
                    questions = listOf(
                        QuizQuestion(
                            prompt = "Cuộc Cách mạng công nghiệp lần thứ nhất khởi phát đầu tiên ở quốc gia nào?",
                            hintOrPhonetic = "Thế kỷ XVIII với máy hơi nước",
                            correctAnswer = "Nước Anh",
                            distractors = listOf("Nước Pháp", "Hoa Kỳ", "Đức"),
                            explanation = "Cách mạng công nghiệp lần thứ nhất bắt đầu ở Anh vào nửa sau thế kỷ XVIII.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Trụ sở chính của Liên Hợp Quốc (United Nations) đặt tại thành phố nào?",
                            hintOrPhonetic = "Thành lập năm 1945",
                            correctAnswer = "New York",
                            distractors = listOf("Geneva", "Paris", "London"),
                            explanation = "Trụ sở chính Liên Hợp Quốc nằm tại Manhattan, New York (Hoa Kỳ).",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Đại dương nào có diện tích lớn nhất trên Trái Đất?",
                            hintOrPhonetic = "Chiếm gần 1/3 diện tích bề mặt",
                            correctAnswer = "Thái Bình Dương",
                            distractors = listOf("Đại Tây Dương", "Ấn Độ Dương", "Bắc Băng Dương"),
                            explanation = "Thái Bình Dương là đại dương lớn nhất và sâu nhất hành tinh.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Ai là người đặt chân lên Mặt Trăng đầu tiên vào năm 1969?",
                            hintOrPhonetic = "Sứ mệnh Apollo 11",
                            correctAnswer = "Neil Armstrong",
                            distractors = listOf("Yuri Gagarin", "Buzz Aldrin", "John Glenn"),
                            explanation = "Neil Armstrong bước xuống bề mặt Mặt Trăng vào ngày 20/7/1969.",
                            speechText = ""
                        ),
                        QuizQuestion(
                            prompt = "Đường kinh tuyến gốc (0 độ) đi qua đài thiên văn nào?",
                            hintOrPhonetic = "Múi giờ chuẩn GMT",
                            correctAnswer = "Greenwich (Luân Đôn)",
                            distractors = listOf("Paris", "Roma", "Tokyo"),
                            explanation = "Kinh tuyến gốc 0° đi qua Đài thiên văn Hoàng gia Greenwich ở Anh.",
                            speechText = ""
                        )
                    )
                )
            )
        )
    )
}
