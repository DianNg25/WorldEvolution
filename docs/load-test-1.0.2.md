# Thử tải WorldEvolution 1.0.2 với 32 bot

## Cách đo

Paper 1.21.4 build 232 chạy trên Java 21, Windows, JVM dùng tối đa 1.800 MiB heap và đặt `ActiveProcessorCount=4`. Khoảng cách mô phỏng và hiển thị đều là 3 chunk. Server thử nghiệm dùng thế giới phẳng, tắt sinh quái tự nhiên. Bot kết nối từ cùng máy.

Mỗi lượt có 32 kết nối Minecraft thực trong 1.200 tick, khoảng một phút. Bot đứng ở bốn vùng, gửi gói quay đầu và vung tay. Công cụ kiểm thử trên server phát 30.720 sự kiện Bukkit mô phỏng đào quặng, chặt gỗ, đặt block và cây trồng phát triển. Nó còn tạo 64 zombie, yêu cầu xem điểm 960 lần và gọi `/wevo reload` ở tick thử nghiệm 300, 600 và 900. Hai bản plugin dùng cấu hình mặc định, mỗi lượt bắt đầu với 20.000 vùng có điểm giả lập.

Bỏ 150 tick đầu mỗi lượt khi tính thống kê để giảm ảnh hưởng của khởi động. MSPT là thời gian xử lý mỗi tick do Paper báo ở `ServerTickEndEvent`. P95 là mốc mà 95% số tick xử lý xong trong thời gian đó. Thời gian reload đo trên luồng chính từ lúc gọi lệnh đến khi lệnh trả về. Ở 1.0.2, phần ghi tệp có thể tiếp tục sau khi lệnh trả về.

## Kết quả

| Phiên bản | Lượt | MSPT trung bình | P95 (ms) | Tick dài nhất (ms) | Tick trên 50 ms | Reload trung bình (ms) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1.0.1 | 2 | 27,60 | 63,37 | 154,73 | 763/2.100 | 70,77 |
| Không có WorldEvolution | 1 | 27,83 | 62,95 | 79,61 | 438/1.050 | — |
| 1.0.2 | 2 | 28,47 | 62,65 | 87,80 | 819/2.100 | 8,82 |

Cả 5 lượt đều đạt khoảng 20 TPS trung bình và giữ đủ 32 kết nối. Không phát hiện lỗi WorldEvolution. Bốn lượt bật plugin đều lưu đủ 20.004 vùng sau khi dừng. Bốn vùng có hoạt động đều đạt điểm kỳ vọng. Lượt đối chứng dùng cùng bot và sự kiện, các lệnh của WorldEvolution không có trình xử lý.

Sáu lần reload của bản 1.0.1 mất 45,33–108,49 ms. Bản 1.0.2 mất 6,02–13,75 ms. Thời gian luồng chính bận xử lý lệnh giảm khoảng 87,5%. Thời gian trung bình mỗi tick của toàn server tăng 0,87 ms và tỷ lệ tick trên 50 ms cũng tăng. Chưa đủ dữ liệu để kết luận hiệu năng chung được cải thiện.

## Giới hạn

Tick chậm vẫn xuất hiện khi tắt plugin. Thử nghiệm ngắn này chưa đo độ trễ mạng bên ngoài, tải sinh chunk mới, nhiều plugin chạy cùng lúc hay hoạt động liên tục trong nhiều giờ. Không dùng số bot làm giới hạn người chơi cho server thật.
