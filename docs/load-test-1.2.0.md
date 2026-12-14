# WorldEvolution 1.2.0 • Kiểm thử trên Paper

## Môi trường

- Windows, Java 21, Paper 1.21.4 build 232, bộ nhớ heap tối đa 1.800 MiB, `ActiveProcessorCount=4`.
- Thế giới phẳng cục bộ, tầm nhìn và mô phỏng 3 chunk, 32 kết nối bot Minecraft. Cả 4 vùng có người chơi đều đạt 15 tổ hợp. Tệp ban đầu có thêm 20.000 vùng giả lập.
- Mỗi lượt dài 1.200 tick kể từ khi 32 bot có mặt. Bot gửi gói quay đầu và vung tay. Công cụ kiểm thử trên server tạo 64 zombie, phát 30.720 sự kiện Bukkit mô phỏng khai thác, chặt gỗ, xây cao và cây trồng lớn. Nó gọi `/wevo` 960 lần và `/wevo reload` 3 lần.
- Dùng lệnh quản trị để chủ động chọn sự kiện và cố định thời gian thế giới trong bài thử tải. Thử lịch tự nhiên, xác suất theo số quái, chuyển ngày và phần thưởng trong bài kiểm tra riêng có tăng tốc thời gian.

## Kết quả với 32 bot

| Kịch bản | Thời gian | MSPT trung bình | P95 | Tick dài nhất | Tick trên 50 ms |
| --- | ---: | ---: | ---: | ---: | ---: |
| Chuyển qua bốn sự kiện | 59,99 s | 27,67 ms | 62,95 ms | 136,95 ms | 159/1.200 |
| Trăng máu xuyên suốt | 60,00 s | 27,37 ms | 57,05 ms | 104,62 ms | 91/1.200 |

Các mức trên bao gồm cả tick mở GUI đầu tiên. P95 là ngưỡng mà 95% số tick hoàn tất trong thời gian đó. Đo bằng `ServerTickEndEvent` của Paper nên số liệu gồm cả công việc của server và công cụ thử tải.

Cả hai lượt đạt trung bình khoảng 20 TPS. Tất cả 32 bot giữ kết nối, nhận BossBar và bảng 54 ô. Công cụ kiểm tra biểu tượng sự kiện trên cả 32 bảng ở 4 thời điểm trong mỗi lượt. Không thấy lỗi plugin trong log. Sau khi dừng, mỗi tệp lưu có đủ 20.004 vùng với 6 cột điểm. Server khôi phục đúng sự kiện khi khởi động lại.

## Sửa độ trễ khi nạp cấu hình

Trước khi sửa, ba lần `/wevo reload` trong bài chuyển sự kiện mất 11,69 / 106,18 / 19,92 ms. Bản phát hành bỏ việc sao chép toàn bộ dữ liệu vùng mỗi khi reload nếu tốc độ giảm điểm không đổi. Nếu tốc độ thay đổi, plugin áp dụng tốc độ cũ cho khoảng thời gian đã qua trước khi dùng giá trị mới. Tự lưu định kỳ và lưu khi tắt vẫn hoạt động.

Lặp lại kịch bản chuyển sự kiện cho kết quả 6,84 / 5,19 / 4,85 ms. Đây là thời gian luồng chính xử lý lệnh, khác với thời gian cả tick. Mỗi lượt chỉ có ba lần đo lệnh.

## Chức năng

- 20 kiểm thử JUnit gồm các bài thử điểm vùng, lưu dữ liệu, tổ hợp và lịch sự kiện. Kiểm tra cả giới hạn xác suất, lượt chọn ban ngày, chống xét trùng sau reload, kết thúc đúng một lần và chuyển giờ ngược.
- Trên Paper, dùng một tài khoản bot Survival và các sự kiện thử có kết quả xác định. Cho mỗi quái hạ được tăng 100 điểm phần trăm xác suất, đặt ngưỡng boss là 1 và xác suất boss 100% trong bài thử. Kiểm tra XP, sát thương, điều kiện kết thúc, phần thưởng boss, chống sinh trùng và quyền điều khiển. Cấu hình phát hành vẫn dùng xác suất mặc định.
- Kiểm tra nông sản tăng từ 1 lên 2, quặng 4 XP tăng lên 6, quặng 0 XP vẫn là 0. Cây gỗ mọc trong Rừng hồi sinh giảm điểm chặt cây từ 20 xuống 6. Kiểm tra dừng thủ công không sinh boss.
- Vẫn có tick chậm. Đây là hai lượt thử ngắn trên một máy. Chưa đo tải khám phá chunk, mạng Internet, hoạt động liên tục nhiều giờ hoặc tương tác với plugin khác.

## Kiểm tra nhanh sau khi cài

Trên server thử nghiệm, dùng `/wevo event` để xem trạng thái. Với quyền quản trị, chạy `/wevo event stop` rồi `/wevo event start bloodmoon`. Kiểm tra ô sự kiện, BossBar, phần thưởng và `/wevo event` sau khi hạ quái. Kết thúc bằng `/wevo event stop`. Thử lần lượt các mã `harvest`, `veins`, `renewal`. Nếu dùng console, thêm tên thế giới vào cuối lệnh mở hoặc dừng.
