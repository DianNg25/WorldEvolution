# Kiểm thử WorldEvolution 1.1.0

## Điều kiện thử

Paper 1.21.4 build 232, Java 21, Windows. Máy chủ cục bộ dùng heap tối đa 1.800 MiB, `ActiveProcessorCount=4`, tầm nhìn và mô phỏng 3 chunk. Dùng thế giới phẳng, tắt sinh quái tự nhiên và dùng công cụ kiểm thử riêng để tạo 64 zombie với lý do sinh tự nhiên. JAR phát hành chỉ chứa plugin WorldEvolution.

Mỗi lượt có 32 kết nối Minecraft từ cùng máy, 4 vùng đông người và 20.000 bản ghi vùng bổ sung. Bot gửi gói quay đầu, vung tay và nhận dữ liệu giao diện. Công cụ kiểm thử phát 30.720 sự kiện Bukkit mô phỏng đào mỏ, chặt cây, xây cao, cây lớn, yêu cầu `/wevo` 960 lần và chạy `/wevo reload` 3 lần. Mỗi lượt tính từ khi đủ 32 người, dài 1.200 tick. Không tính thời gian khởi động và đăng nhập.

## Kết quả

Bảng dưới tính cả tick đầu tiên. MSPT đo bằng `ServerTickEndEvent` của Paper. P95 là mốc mà 95% số tick hoàn thành trong khoảng thời gian đó. Một tick ở 20 TPS có ngân sách 50 ms.

| Lượt | Thời gian (s) | MSPT trung bình | P95 (ms) | Lớn nhất (ms) | Tick trên 50 ms |
| --- | ---: | ---: | ---: | ---: | ---: |
| Bản thử trước khi chia lượt mở bảng | 60,00 | 22,68 | 70,68 | 214,92 | 108 |
| Bản phát hành, 4 vùng bắt đầu từ 0 | 60,00 | 20,11 | 50,08 | 185,70 | 61 |
| Bản phát hành, 4 vùng đủ 15 tổ hợp ngay từ đầu | 60,00 | 18,43 | 38,34 | 188,08 | 21 |

Trong hai lượt chạy bản phát hành, cả 32 bot đều nhận bảng 54 ô và BossBar. Tại tick thứ 9 sau lệnh mở bảng, cả 32 người đều có bảng đang mở. Không có mất kết nối trong thời gian đo hoặc lỗi plugin trong log. Khi dừng server, mỗi tệp dữ liệu có đủ 20.004 vùng và đúng sáu cột điểm.

Bản phát hành mở tối đa 4 bảng mới mỗi tick và dùng lại mẫu giao diện cho các trạng thái vùng giống nhau. Bảng đang mở không bị mở lại khi gõ lệnh lần nữa. Vẫn có tick vượt 50 ms, nhất là khi bắt đầu đồng thời nhiều hoạt động. Số đo của toàn server bao gồm cả Paper và công cụ thử tải. Hai lượt ngắn không đủ để suy ra sức chứa tối đa, hiệu năng qua Internet, khi sinh chunk mới hay khi cài nhiều plugin.

## Kiểm thử chức năng

- 14 kiểm thử JUnit gồm nạp điểm từ bản cũ, đủ 15 cặp, 64 trạng thái đạt ngưỡng, suy giảm điểm, ranh giới vùng, ghi liên tiếp và xử lý lỗi lưu.
- Thử nâng cấp từ cấu hình 1.0.2 có ngưỡng tùy chỉnh. Kiểm tra tệp sao lưu, bốn chỉ số cũ, hai chỉ số mới và khả năng lưu sáu chỉ số.
- Thử riêng trên Paper với sáu chỉ số cùng đạt ngưỡng, xác suất tổ hợp 100% và bốn hiệu ứng cơ bản 0%. Kiểm tra bằng sự kiện mô phỏng, vật phẩm rơi, trang bị, hiệu ứng, XP, sát thương và điểm của vùng. Kiểm tra cả thao tác nhấn, kéo vật phẩm, bật tắt BossBar, tắt một tổ hợp, tắt toàn bộ tổ hợp và tắt GUI.
