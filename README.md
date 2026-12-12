# WorldEvolution 1.0.0

Plugin sinh tồn cho Minecraft Java, biên dịch với Spigot API 1.21.4 và Java 21. Mỗi vùng 128 × 128 block trong mỗi thế giới có lịch sử riêng. Người chơi có thể đổi chiến thuật, chuyển vùng hoặc trồng rừng để giảm tác động.

## Cài đặt

1. Tải [WorldEvolution-1.0.0.jar](https://github.com/DianNg25/WorldEvolution/raw/refs/heads/main/dist/WorldEvolution-1.0.0.jar).
2. Dừng server Paper hoặc Spigot 1.21.4, chép JAR vào thư mục `plugins/` và khởi động lại. Không cần plugin phụ thuộc.
3. Vào game và gõ `/wevo`. Chỉnh `plugins/WorldEvolution/config.yml` rồi chạy `/wevo reload`.

## Quy luật mặc định

| Hoạt động Survival | Ngưỡng điểm | Phản ứng trong vùng |
| --- | ---: | --- |
| Bắn tên bằng cung hoặc nỏ | 24 | 60% zombie thường sinh tự nhiên có khiên. Khi cầm khiên, chúng giảm 60% sát thương tên từ phía trước. |
| Đặt block đặc từ 32 block trên mực nước biển | 40 | 45% zombie thường sinh tự nhiên có thể leo tường khi đang đuổi người chơi ở cao hơn. |
| Đào quặng hoặc ancient debris | 96 | 30% cơ hội giảm một món trong một chồng vật phẩm rơi có ít nhất hai món. Giữ nguyên block quặng rơi ra. |
| Chặt gỗ thuộc nhóm LOGS | 80 | 40% cơ hội trì hoãn một lượt lớn của lúa mì, cà rốt, khoai tây hoặc củ dền. Cây gỗ mọc thành công giảm 6 điểm. |

Mỗi sự kiện hợp lệ cộng 1 điểm. Điểm giảm liên tục 4 điểm mỗi giờ thực, kể cả khi tắt server, tối đa bằng hai lần ngưỡng. Giao diện làm tròn xuống. Zombie giữ đặc tính đã nhận khi rời vùng hoặc khi điểm giảm. Plugin tính cả gỗ và quặng do người chơi đặt lại. Hãy thêm các thế giới cần loại trừ vào `disabled-worlds`.

## Lệnh

- `/wevo status` xem bốn chỉ số tại vị trí hiện tại. Chấm đỏ đánh dấu ngưỡng đang kích hoạt.
- `/wevo reload` nạp lại cấu hình.
- `/wevo reset confirm` xóa điểm của vùng đang đứng.

Hai lệnh quản trị cần quyền `worldevolution.admin`, mặc định cấp cho OP. Tên lệnh đầy đủ là `/worldevolution`.

Dữ liệu được lưu mỗi 60 giây và khi plugin tắt vào `plugins/WorldEvolution/regions.properties`. Sao lưu tệp này trước khi chỉnh sửa thủ công lúc server đã tắt.

## Phát triển và kiểm tra

Dùng JDK 21 và Maven 3.9, chạy `mvn clean package`. Lấy bản biên dịch trong `target/`. Bộ kiểm thử JUnit bao gồm ranh giới vùng, ngưỡng kích hoạt, phục hồi, lưu và đọc điểm, dữ liệu lỗi.

Để thử trên server riêng, tạm đặt các ngưỡng thành 2, xác suất thành 100 và `decay-per-hour` thành 0. Chạy `/wevo reload`, thực hiện từng hoạt động hai lần trong Survival rồi kiểm tra `/wevo`. Quan sát zombie sinh tự nhiên vào ban đêm, sau đó khởi động lại để đối chiếu điểm. Khôi phục cấu hình sau khi thử.
