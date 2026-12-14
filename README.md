# WorldEvolution 1.2.0

Plugin sinh tồn tiếng Việt cho Paper và Spigot **1.21.4**, Java 21. Mỗi vùng 128 × 128 block có sáu chỉ số chung cho người chơi trong vùng. Khi hai chỉ số cùng đạt ngưỡng, một tổ hợp mới có thể xuất hiện. Chẳng hạn, nông dân thu hoạch đủ nhiều có thể giúp phục hồi mỏ của cả vùng.

[Tải WorldEvolution-1.2.0.jar](https://github.com/DianNg25/WorldEvolution/releases/download/v1.2.0/WorldEvolution-1.2.0.jar) · [GitHub Releases](https://github.com/DianNg25/WorldEvolution/releases/tag/v1.2.0) · [Kiểm thử với 32 bot](docs/load-test-1.2.0.md)

## Cài đặt và nâng cấp

1. Tắt server và sao lưu cả thư mục `plugins/WorldEvolution/`. Chuyển JAR cũ ra ngoài thư mục `plugins/`.
2. Đặt JAR mới vào `plugins/`, khởi động lại. Không cần plugin phụ thuộc.
3. Mở `/wevo`. Chỉnh `plugins/WorldEvolution/config.yml` nếu cần rồi dùng `/wevo reload`.

Khi nâng cấp từ 1.0.x, plugin giữ lại bốn cột điểm cũ và khởi tạo hai cột mới bằng 0. Khi gặp dữ liệu cũ, nó sao lưu tệp gốc thành `regions-pre-1.1.properties`. Với cấu hình cũ chưa có mục `events`, plugin tạo `config-pre-1.2.yml` trước khi bổ sung mục thiếu. Các tệp sao lưu đã có sẽ được giữ nguyên. Muốn hạ phiên bản, tắt server rồi khôi phục cả JAR và dữ liệu tương ứng từ bản sao lưu. Bản 1.0.x không đọc được tệp sáu chỉ số.

## Sự kiện thế giới

Mỗi Overworld có lịch và bộ đếm riêng. Nether, The End và các thế giới trong `disabled-worlds` không tham gia. Mỗi thế giới chỉ có một sự kiện cùng lúc. Gõ `/wevo event` để xem trạng thái, số tick còn lại và tiến độ săn quái. Tên sự kiện cũng xuất hiện trên BossBar và ở giữa hàng thứ hai trong GUI.

| Sự kiện | Điều kiện mặc định | Hiệu ứng |
| --- | --- | --- |
| Trăng máu • `bloodmoon` | Lúc 13.000 tick, xác suất 10% cộng 1 điểm phần trăm cho mỗi quái đã hạ, tối đa 70% | Quái gây thêm 25% sát thương cho người chơi Survival, kể cả đạn do quái bắn. Hạ quái có XP thưởng thêm 2 XP. BossBar đỏ, bầu trời tối hơn khi bật thanh, có âm thanh và hạt đỏ. |
| Mùa bội thu • `harvest` | 15% buổi sáng | 50% cơ hội thêm một nông sản khi thu hoạch cây chín có vật phẩm rơi. Cộng dồn với Ruộng bậc thang nếu chồng còn chỗ. |
| Mạch quặng • `veins` | 12% buổi sáng | Thêm 2 XP cho quặng có XP. Không tạo XP cho quặng vốn không cho XP. |
| Rừng hồi sinh • `renewal` | 13% buổi sáng | Mỗi cây gỗ mọc giảm thêm 8 điểm chặt cây, cộng dồn với Tái sinh rừng. |

Ba sự kiện ban ngày dùng chung một lượt chọn theo thứ tự trong bảng. Mặc định 60% buổi sáng không có sự kiện. Đặt tổng xác suất ban ngày không quá 100%. Sự kiện ban ngày kết thúc ở 12.000 tick, Trăng máu kết thúc khi sang ngày mới. Nếu lần đầu cài giữa một khung giờ, plugin xét khung giờ hiện tại. Lịch dùng giờ của thế giới Minecraft, nên khi đóng băng giờ bằng gamerule, cần dùng lệnh để kết thúc sự kiện. Trạng thái và bộ đếm được lưu trong dữ liệu thế giới. Sao lưu thế giới cùng với thư mục plugin.

Chỉ tính quái thuộc nhóm Monster do người chơi Survival hạ. Sau lượt xét Trăng máu, bộ đếm xác suất được đặt về 0. Trong Trăng máu, số quái hạ được tính riêng. Nếu hạ ít nhất 15 quái, khi đêm kết thúc có 40% cơ hội xuất hiện **Chúa Trăng Máu** gần người chơi Survival. Cần có mặt đất phù hợp trong chunk đang tải và độ khó khác Peaceful. Boss là zombie 60 HP, tồn tại tối đa 5 phút và có thể rơi 3 mảnh thạch anh tím kèm 20 XP thưởng. Không có boss mới khi quản trị viên dùng lệnh dừng.

Có thể tắt riêng từng sự kiện ở `events.<id>.enabled`, tắt boss tại `events.bloodmoon.boss.enabled` hoặc tắt tất cả ở `events.enabled`. Xem [config.yml](src/main/resources/config.yml).

## Lệnh và giao diện

| Lệnh | Chức năng |
| --- | --- |
| `/wevo` | Bảng 54 ô. Hàng đầu có điểm của sáu hoạt động. Di chuột lên 15 biểu tượng ở giữa để xem điều kiện và xác suất. Hàng cuối có nút cập nhật, ẩn/hiện BossBar và đóng. |
| `/wevo status` | Xem điểm và tổ hợp đang bật dưới dạng văn bản. |
| `/wevo bar` | Đổi trạng thái BossBar cá nhân. Lựa chọn được lưu trên người chơi. |
| `/wevo event` | Xem thông tin sự kiện và tiến độ. |
| `/wevo event start <id> [world]` | Mở thủ công khi chưa có sự kiện, mặc định 6.000 tick thế giới. Ví dụ `/wevo event start bloodmoon world`. |
| `/wevo event stop [world]` | Kết thúc ngay, không xét lại trong cùng buổi. |
| `/wevo reload` | Quản trị viên nạp lại cấu hình, áp dụng cho cả bảng đang mở. |
| `/wevo reset confirm` | Quản trị viên xóa điểm trong vùng hiện tại. |

Lệnh đầy đủ là `/worldevolution`. Khi dùng console, ghi tên thế giới ở cuối lệnh mở hoặc dừng sự kiện. Các lệnh mở, dừng, nạp lại và đặt lại cần quyền `worldevolution.admin`, mặc định cấp cho OP.

BossBar hiện tọa độ vùng, tiến độ trung bình của sáu hoạt động và số tổ hợp đang bật. Mỗi chỉ số đóng góp tối đa 100% ngưỡng của nó. Bảng và BossBar cập nhật mỗi 20 tick. Đặt `gui-enabled: false` để `/wevo` hiển thị văn bản, `bossbar-enabled: false` để tắt thanh cho cả server và `combo-messages: false` để ẩn tên tổ hợp trong thông báo đạt ngưỡng.

## Quy luật mặc định

| Hoạt động Survival | Ngưỡng điểm | Phản ứng trong vùng |
| --- | ---: | --- |
| Bắn tên bằng cung hoặc nỏ | 24 | 60% zombie thường sinh tự nhiên có khiên. Khi cầm khiên, chúng giảm 60% sát thương tên từ phía trước. |
| Đặt block đặc từ 32 block trên mực nước biển | 40 | 45% zombie thường sinh tự nhiên có thể leo tường khi đang đuổi người chơi ở cao hơn. |
| Đào quặng hoặc ancient debris | 96 | 30% cơ hội giảm một món trong một chồng vật phẩm rơi có ít nhất hai món. Giữ nguyên block quặng rơi ra. |
| Chặt gỗ thuộc nhóm LOGS | 80 | 40% cơ hội trì hoãn một lượt lớn của lúa mì, cà rốt, khoai tây hoặc củ dền. Cây gỗ mọc thành công giảm 6 điểm. |
| Săn quái | 32 | Hạ sinh vật thuộc nhóm Monster. Tính theo vị trí quái chết. |
| Thu hoạch | 64 | Phá cây lúa mì, cà rốt, khoai tây hoặc củ dền đã chín. |

Mỗi sự kiện hợp lệ cộng 1 điểm. Điểm giảm liên tục 4 điểm mỗi giờ thực, kể cả khi tắt server, tối đa bằng hai lần ngưỡng. Điểm hiển thị và ngưỡng chỉ giảm khi đã trừ đủ một điểm. Zombie giữ đặc tính đã nhận khi rời vùng hoặc khi điểm giảm. Plugin tính cả gỗ và quặng do người chơi đặt lại. Hãy thêm các thế giới cần loại trừ vào `disabled-worlds`.

## 15 tổ hợp

Hai chỉ số phải cùng đạt ngưỡng tại thời điểm xét hiệu ứng. Mỗi tổ hợp có xác suất riêng cho mỗi sự kiện phù hợp. Các hiệu ứng có thể cộng dồn. Khi điểm giảm dưới ngưỡng, vùng ngừng cấp hiệu ứng mới. Các đặc tính đã cấp cho mob vẫn giữ theo thời hạn của chúng.

| Tổ hợp | Điều kiện | Xác suất | Hiệu ứng | Khóa trong `combos` |
| --- | --- | ---: | --- | --- |
| Công thành | Bắn cung + Xây trên cao | 35% | Zombie vừa mang khiên vừa leo tường. | `siege` |
| Giáp mỏ | Bắn cung + Khai khoáng | 40% | Bộ xương đội mũ sắt nếu còn trống. | `iron-guard` |
| Nhện săn đêm | Bắn cung + Chặt cây | 35% | Nhện nhận Tốc độ I trong 60 giây. | `stalker` |
| Thiện xạ | Bắn cung + Săn quái | 30% | Hạ quái bằng tên nhận thêm 2 XP. | `marksman` |
| Luyện tập đồng quê | Bắn cung + Thu hoạch | 20% | Thu hoạch cây chín nhận thêm 1 XP. | `field-training` |
| Nhện núi | Xây trên cao + Khai khoáng | 45% | Nhện nhận Nhảy cao II trong 60 giây. | `cliff-spider` |
| Tán rừng | Xây trên cao + Chặt cây | 100% | Cây gỗ mọc giảm 6 điểm xây trên cao. | `canopy` |
| Tiếp đất | Xây trên cao + Săn quái | 100% | Giảm 25% sát thương khi rơi. | `soft-landing` |
| Ruộng bậc thang | Xây trên cao + Thu hoạch | 30% | Thu hoạch trên cao được thêm 1 nông sản. | `terraces` |
| Hoang hóa | Khai khoáng + Chặt cây | 20% | Thêm một lần xét trì hoãn cây lớn. | `drought` |
| Thợ mỏ lão luyện | Khai khoáng + Săn quái | 35% | Quặng có XP cho thêm 1 XP. | `prospector` |
| Luân canh | Khai khoáng + Thu hoạch | 25% | Thu hoạch giảm 2 điểm khai khoáng. | `rotation` |
| Tơ rừng | Chặt cây + Săn quái | 30% | Hạ nhện nhận thêm 1 sợi tơ. | `silk` |
| Tái sinh rừng | Chặt cây + Thu hoạch | 100% | Cây gỗ mọc giảm thêm 6 điểm chặt cây. | `reforest` |
| Sức sống | Săn quái + Thu hoạch | 20% | Hạ quái nhận Hồi phục I trong 3 giây. | `vitality` |

- Tắt từng tổ hợp bằng `enabled: false` hoặc `chance: 0`. Dùng `combos-enabled: false` để dừng toàn bộ tổ hợp. Các hiệu ứng cơ bản vẫn dùng xác suất riêng.
- Chỉ quái sinh tự nhiên nhận đặc tính lúc xuất hiện. Hiệu ứng Công thành cần ô tay phụ trống để trang bị khiên. Thiện xạ yêu cầu tên do người hạ quái bắn và quái có XP.
- Ruộng bậc thang dùng cùng độ cao với xây trên cao và chỉ tăng chồng nông sản còn chỗ. Với mặc định, Hoang hóa cho xác suất hoãn tổng cộng 52% (40% cộng 20% của 60% còn lại).
- Tái sinh rừng nâng số điểm chặt cây được trừ từ 6 lên 12. Tán rừng tính theo điểm trước khi cây mọc.

## Lưu dữ liệu và phát triển

Cứ 1.200 tick (khoảng 60 giây ở 20 TPS), plugin ghi các thay đổi vào `plugins/WorldEvolution/regions.properties` nếu có. Khi tắt bình thường, server chờ ghi xong bản cuối. Nếu tiến trình bị dừng đột ngột, các thay đổi chưa ghi có thể mất. Sao lưu tệp này trước khi chỉnh sửa thủ công lúc server đã tắt.

Biên dịch bằng JDK 21 và Maven 3.9 với `mvn clean package`. Lấy JAR trong `target/`. Xem [cấu hình mặc định](src/main/resources/config.yml) và [bài thử tải 1.0.2](docs/load-test-1.0.2.md).
