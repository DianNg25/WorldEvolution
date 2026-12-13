# WorldEvolution 1.0.2

Plugin sinh tồn cho Minecraft Java, biên dịch với Spigot API 1.21.4 và Java 21. Mỗi vùng 128 × 128 block trong mỗi thế giới có lịch sử riêng. Người chơi có thể đổi chiến thuật, chuyển vùng hoặc trồng rừng để giảm tác động.

## Cài đặt

1. Tải [WorldEvolution-1.0.2.jar](https://github.com/DianNg25/WorldEvolution/raw/refs/heads/main/dist/WorldEvolution-1.0.2.jar).
2. Dừng server Paper hoặc Spigot 1.21.4. Nếu đang dùng bản cũ, chuyển JAR cũ ra khỏi `plugins/` và giữ nguyên thư mục dữ liệu. Chép JAR mới vào `plugins/` rồi khởi động lại.
3. Vào game và gõ `/wevo`. Chỉnh `plugins/WorldEvolution/config.yml` rồi chạy `/wevo reload`.

## Tối ưu trong 1.0.2

- Luồng chính chụp lại điểm các vùng. Một luồng riêng chuyển dữ liệu sang văn bản và ghi tệp. Khi có nhiều yêu cầu liên tiếp, chỉ bản mới nhất chờ ghi sau bản đang xử lý.
- Plugin dùng lại các giá trị cấu hình cho đến khi chạy `/wevo reload`. Zombie sinh tự nhiên chỉ cần tra cứu vùng một lần cho cả hai đặc tính.
- Định dạng dữ liệu và cấu hình cũ vẫn dùng được. Xem [kết quả thử tải với 32 bot](docs/load-test-1.0.2.md).

## Bản sửa 1.0.1

- Cả bốn hoạt động đều kích hoạt đúng ngưỡng khi thời gian giữa các lượt chưa đủ để mất một điểm. Với tốc độ mặc định, mỗi 15 phút vùng mất một điểm.
- Zombie leo tường được theo dõi từ lúc sinh hoặc khi vùng được nạp lại. Chúng có thể leo ngay cả khi server gán mục tiêu mà không phát sự kiện đổi mục tiêu.

## Quy luật mặc định

| Hoạt động Survival | Ngưỡng điểm | Phản ứng trong vùng |
| --- | ---: | --- |
| Bắn tên bằng cung hoặc nỏ | 24 | 60% zombie thường sinh tự nhiên có khiên. Khi cầm khiên, chúng giảm 60% sát thương tên từ phía trước. |
| Đặt block đặc từ 32 block trên mực nước biển | 40 | 45% zombie thường sinh tự nhiên có thể leo tường khi đang đuổi người chơi ở cao hơn. |
| Đào quặng hoặc ancient debris | 96 | 30% cơ hội giảm một món trong một chồng vật phẩm rơi có ít nhất hai món. Giữ nguyên block quặng rơi ra. |
| Chặt gỗ thuộc nhóm LOGS | 80 | 40% cơ hội trì hoãn một lượt lớn của lúa mì, cà rốt, khoai tây hoặc củ dền. Cây gỗ mọc thành công giảm 6 điểm. |

Mỗi sự kiện hợp lệ cộng 1 điểm. Điểm giảm liên tục 4 điểm mỗi giờ thực, kể cả khi tắt server, tối đa bằng hai lần ngưỡng. Điểm hiển thị và ngưỡng chỉ giảm khi đã trừ đủ một điểm. Zombie giữ đặc tính đã nhận khi rời vùng hoặc khi điểm giảm. Plugin tính cả gỗ và quặng do người chơi đặt lại. Hãy thêm các thế giới cần loại trừ vào `disabled-worlds`.

## Lệnh

- `/wevo status` xem bốn chỉ số tại vị trí hiện tại. Chấm đỏ đánh dấu ngưỡng đang kích hoạt.
- `/wevo reload` nạp lại cấu hình.
- `/wevo reset confirm` xóa điểm của vùng đang đứng.

Hai lệnh quản trị cần quyền `worldevolution.admin`, mặc định cấp cho OP. Tên lệnh đầy đủ là `/worldevolution`.

Cứ 1.200 tick (khoảng 60 giây ở 20 TPS), plugin ghi các thay đổi vào `plugins/WorldEvolution/regions.properties` nếu có. Khi tắt bình thường, server chờ ghi xong bản cuối. Nếu tiến trình bị dừng đột ngột, các thay đổi chưa ghi có thể mất. Sao lưu tệp này trước khi chỉnh sửa thủ công lúc server đã tắt.

## Phát triển và kiểm tra

Dùng JDK 21 và Maven 3.9, chạy `mvn clean package`. Lấy bản biên dịch trong `target/`. Bộ kiểm thử JUnit bao gồm ranh giới vùng, ngưỡng kích hoạt, phục hồi, lưu và đọc điểm, dữ liệu lỗi.

Để thử trên server riêng, tạm đặt các ngưỡng thành 2, xác suất thành 100 và `decay-per-hour` thành 0. Chạy `/wevo reload`, thực hiện từng hoạt động hai lần trong Survival rồi kiểm tra `/wevo`. Quan sát zombie sinh tự nhiên vào ban đêm, sau đó khởi động lại để đối chiếu điểm. Khôi phục cấu hình sau khi thử.
