package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ImportResultDto;
import com.example.ecommerce.dto.request.product.CreateProductRequest;
import com.example.ecommerce.dto.request.product.UpdateProductRequest;
import com.example.ecommerce.dto.response.ProductAuditResponse;
import com.example.ecommerce.dto.response.ProductResponse;
import com.example.ecommerce.service.ProductService;
import com.example.ecommerce.service.ProductAuditService;
import com.example.ecommerce.service.ProductImportService;
import com.example.ecommerce.service.ProductImageUpdateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "Sản phẩm (Products)", description = "Tra cứu, tìm kiếm, gợi ý và quản trị sản phẩm; nhập sản phẩm từ CSV.")
public class ProductController {
    private final ProductService productService;
    private final ProductImportService productImportService;
    private final ProductImageUpdateService productImageUpdateService;
    private final ProductAuditService productAuditService;

    @GetMapping("/managed") @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    @Operation(summary="Sản phẩm trong phạm vi quản lý",description="ADMIN xem toàn bộ; PO chỉ xem sản phẩm thuộc category hiện được giao. Chưa phân công trả trang rỗng.")
    public Page<ProductResponse> managed(@RequestParam(required=false) String keyword,@RequestParam(required=false) String status,@RequestParam(required=false) Long categoryId,@ParameterObject Pageable pageable){return productService.managedProducts(keyword,status,categoryId,pageable);}

    @Operation(summary = "Nhập sản phẩm từ file CSV", description = """
            Dành cho ADMIN hoặc PRODUCT_OWNER. Gửi multipart/form-data với field file là CSV UTF-8,
            dung lượng tối đa 50 MB; header phải đúng thứ tự name,price,stock,status.
            Mỗi dòng hợp lệ tạo sản phẩm mới, không cập nhật hoặc gộp sản phẩm cùng tên.
            Tên không trống và tối đa 255 ký tự; giá phải dương, tối đa 2 chữ số thập phân;
            stock là số nguyên không âm. Status trống mặc định ACTIVE; query categoryId bắt buộc, phải tồn tại và ACTIVE.
            Nếu PRODUCT_OWNER nhập, sản phẩm được gán cho chính tài khoản đó; ADMIN nhập thì owner để trống.
            Dòng sai dữ liệu được bỏ qua và tính vào failed. Header sai, cú pháp CSV sai hoặc lỗi lưu DB
            hủy toàn bộ transaction nhập. Trả total (không tính header), success và failed; xử lý đồng bộ.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Kết quả số dòng đã đọc, nhập thành công và bị bỏ qua"),
            @ApiResponse(responseCode = "400", description = "File trống, header hoặc cú pháp CSV không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN hoặc PRODUCT_OWNER")
    })
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
    public ResponseEntity<ImportResultDto> importProducts(
            @Parameter(description = "File CSV UTF-8 có header name,price,stock,status", required = true)
            @RequestPart("file") MultipartFile file, @RequestParam Long categoryId, Principal principal) {
        return ResponseEntity.ok(productImportService.importProductsFromCsv(file, principal.getName(), categoryId));
    }

    @Operation(summary = "Tạo sản phẩm mới", description = """
            ADMIN hoặc PO được phân công danh mục được tạo sản phẩm. Gửi JSON bắt buộc name, price, stock, categoryId; các trường tùy chọn là
            status, ownerId, imageUrl. ImageUrl tùy chọn, tối đa 2048 ký tự; backend chỉ lưu đường dẫn ảnh.
            Tên không được trống; giá phải lớn hơn 0, stock bắt buộc và không âm.
            Price bắt buộc; categoryId lấy từ GET /api/categories, phải tồn tại và ACTIVE.
            Không nhận category dạng chuỗi. Status null mặc định ACTIVE.
            Nếu có ownerId, tài khoản phải tồn tại và có role PRODUCT_OWNER; nếu không có thì chưa gán owner.
            Trả thông tin sản phẩm vừa tạo với HTTP 201. Tạo sản phẩm không trừ kho hoặc tạo đơn hàng.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Sản phẩm được tạo thành công",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ProductResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dữ liệu, danh mục hoặc role của owner không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy tài khoản ownerId")
    })
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request, Principal principal){
        return new ResponseEntity<>(productService.createProduct(request, principal.getName()), HttpStatus.CREATED);
    }

    @Operation(summary = "Cập nhật sản phẩm và upload ảnh", description = """
            Hỗ trợ application/json hoặc multipart/form-data trên cùng đường dẫn.
            Với multipart: part data (application/json) chứa thông tin sản phẩm, part image tùy chọn JPEG/PNG
            tối đa 5 MB và 25 triệu pixel. Có image sẽ upload Cloudinary và thay imageUrl;
            không có image và imageUrl null giữ ảnh hiện tại. Chọn Request body content type trong Swagger.
            ADMIN hoặc PO được phân công danh mục được cập nhật sản phẩm theo ID. Gửi JSON gồm name, price, stock, status,
            categoryId và ownerId nếu cần đổi danh mục/người quản lý. Name bắt buộc; giá nếu có phải dương,
            stock nếu có phải không âm. Đây là PUT, không phải cập nhật từng trường bằng PATCH:
            price/stock/status bỏ qua hoặc null sẽ giữ giá trị hiện tại.
            CategoryId null/bỏ qua giữ danh mục hiện tại; khi gửi phải tồn tại và ACTIVE. Không nhận category chuỗi.
            ImageUrl tối đa 2048 ký tự; bỏ qua hoặc gửi null sẽ xóa đường dẫn ảnh hiện tại.
            OwnerId null giữ owner hiện tại; ownerId mới phải thuộc tài khoản PRODUCT_OWNER.
            Thay đổi giá sản phẩm không đổi đơn giá snapshot trong các đơn hàng đã tạo.
            Trả thông tin sản phẩm sau cập nhật; kiểm soát xung đột bằng version tại DB.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Thông tin sản phẩm sau cập nhật"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu, danh mục hoặc role của owner không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm hoặc ownerId"),
            @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION: sản phẩm vừa được thay đổi bởi giao dịch khác")
    })
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    public ResponseEntity<ProductResponse> updateProduct(
            @Parameter(description = "ID sản phẩm cần cập nhật", example = "10") @PathVariable Long id,
            @Valid @RequestBody UpdateProductRequest request, Principal principal){
        return ResponseEntity.ok(productService.updateProduct(id, request, principal.getName()));
    }

    @Operation(summary = "Cập nhật sản phẩm và upload ảnh", description = """
            Dành cho ADMIN hoặc PO được phân công danh mục. Gửi multipart/form-data gồm part data (application/json) chứa UpdateProductRequest
            và part image tùy chọn là ảnh JPEG/PNG tối đa 5 MB (5 × 1024 × 1024 byte), tối đa 25 triệu điểm ảnh.
            Gửi đầy đủ name/price/stock/status như PUT JSON. Khi có image, backend upload Cloudinary và thay imageUrl;
            imageUrl trong data bị bỏ qua. Khi không có image và imageUrl null, giữ ảnh hiện tại.
            Response là ProductResponse với imageUrl HTTPS của Cloudinary, frontend dùng trực tiếp để hiển thị ảnh.
            Các quy tắc giá, tồn kho và owner giữ nguyên. CSV import vẫn có giới hạn riêng 50 MB.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sản phẩm sau cập nhật, kèm imageUrl"),
            @ApiResponse(responseCode = "400", description = "INVALID_IMAGE hoặc dữ liệu sản phẩm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Yêu cầu quyền ADMIN"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm hoặc owner"),
            @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION"),
            @ApiResponse(responseCode = "413", description = "IMAGE_TOO_LARGE: ảnh vượt 5 MB"),
            @ApiResponse(responseCode = "502", description = "IMAGE_STORAGE_ERROR: Cloudinary upload thất bại"),
            @ApiResponse(responseCode = "503", description = "IMAGE_STORAGE_NOT_CONFIGURED: thiếu cấu hình Cloudinary")
    })
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    public ResponseEntity<ProductResponse> updateProductWithImage(
            @PathVariable Long id,
            @Parameter(content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE))
            @Valid @RequestPart("data") UpdateProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image,
            Principal principal) {
        return ResponseEntity.ok(productImageUpdateService.update(id, request, image, principal.getName()));
    }

    @Operation(summary = "Xem chi tiết sản phẩm", description = """
            API công khai, không yêu cầu đăng nhập. Tra cứu sản phẩm theo ID và trả dữ liệu sản phẩm,
            gồm tên, danh mục, giá, tồn kho, trạng thái và thời gian tạo/cập nhật.
            Không tự lọc ACTIVE: sản phẩm INACTIVE vẫn có thể được tra cứu theo ID.
            Stock là số tồn tại thời điểm đọc; khi đặt hoặc sửa đơn, backend kiểm tra tồn kho lại trong transaction.
            Trả 404 nếu ID không tồn tại.
            """)
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Thông tin chi tiết sản phẩm"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm")
    })
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProductById(
            @Parameter(description = "ID sản phẩm cần tra cứu", example = "10") @PathVariable Long id){
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @Operation(summary = "Xem lịch sử chỉnh sửa sản phẩm (Audit Log)", description = """
            Dành cho ADMIN hoặc PRODUCT_OWNER được phân công quản lý danh mục sản phẩm.
            Trả về danh sách các sự kiện thay đổi chi tiết: tạo mới, cập nhật giá, tồn kho,
            thay đổi trạng thái, upload ảnh hoặc nhập CSV theo thứ tự thời gian mới nhất trước.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Danh sách lịch sử thay đổi của sản phẩm"),
            @ApiResponse(responseCode = "403", description = "Không có quyền quản lý danh mục của sản phẩm này"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm")
    })
    @GetMapping("/{id}/audit-history")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
    public ResponseEntity<java.util.List<ProductAuditResponse>> getProductAuditHistory(
            @Parameter(description = "ID sản phẩm cần xem lịch sử", example = "10") @PathVariable Long id,
            Principal principal) {
        String username = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(productAuditService.getAuditHistory(id, username));
    }

    @Operation(summary = "Gợi ý sản phẩm cùng danh mục", description = """
            API công khai. Tìm tối đa 5 sản phẩm khác ID đầu vào, cùng category_id với sản phẩm đang xem; chưa có danh mục thì trả array rỗng
            và có status ACTIVE. Không lọc stock nên kết quả có thể gồm sản phẩm hết hàng;
            không bảo đảm thứ tự giá hoặc độ tương đồng. Sản phẩm đầu vào phải tồn tại nhưng không bắt buộc ACTIVE.
            Trả array ProductResponse, có thể rỗng nếu không có sản phẩm phù hợp; ID không tồn tại trả 404.
            """)
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Danh sách tối đa 5 sản phẩm cùng danh mục, có thể rỗng"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm đầu vào")
    })
    @GetMapping("/{id}/similar")
    public ResponseEntity<java.util.List<ProductResponse>> getSimilarProducts(
            @Parameter(description = "ID sản phẩm dùng làm cơ sở tìm cùng danh mục", example = "10") @PathVariable Long id){
        return ResponseEntity.ok(productService.getSimilarProducts(id));
    }

    @Operation(summary = "Gợi ý sản phẩm thường xuất hiện cùng trong đơn hàng", description = """
            API công khai. Thống kê các sản phẩm khác từng xuất hiện trong cùng đơn với sản phẩm đầu vào,
            chọn tối đa 4 productId có số lần xuất hiện cao nhất rồi lọc các sản phẩm còn ACTIVE.
            Thống kê hiện dùng tất cả trạng thái đơn, không chỉ đơn đã thanh toán; xếp hạng theo số dòng xuất hiện,
            không theo quantity hoặc doanh thu. Không lọc stock và không bảo đảm thứ tự sau khi tải sản phẩm theo ID.
            Nếu không có productId đồng xuất hiện, chuyển sang gợi ý cùng danh mục (tối đa 5 sản phẩm).
            Nếu có lịch sử nhưng các sản phẩm gợi ý đều INACTIVE, trả array rỗng, không chạy fallback.
            ID sản phẩm đầu vào không tồn tại trả 404.
            """)
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Array sản phẩm đồng xuất hiện, hoặc gợi ý cùng danh mục khi chưa có lịch sử"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm đầu vào")
    })
    @GetMapping("/{id}/frequently-bought-together")
    public ResponseEntity<java.util.List<ProductResponse>> getFrequentlyBoughtTogether(
            @Parameter(description = "ID sản phẩm cần tìm các sản phẩm thường đi kèm", example = "10") @PathVariable Long id){
        return ResponseEntity.ok(productService.getFrequentlyBoughtTogether(id));
    }

    @Operation(summary = "Tìm kiếm và lọc danh sách sản phẩm", description = """
            API công khai, trả Page<ProductResponse>. Các bộ lọc được kết hợp bằng AND và đều tùy chọn.
            Keyword tìm theo một phần tên, không phân biệt hoa thường và dấu tiếng Việt (ao tìm được Áo, so mi tìm được sơ mi).
            Status so sánh đúng giá trị sau khi bỏ khoảng trắng.
            CategoryIds là các ID danh mục tồn tại, phân cách dấu phẩy (tối đa100); sản phẩm thuộc một ID trong danh sách. Không dùng categories dạng nhãn.
            MinPrice/maxPrice là cận giá inclusive, không âm và minPrice không được lớn hơn maxPrice.
            InStock=true chỉ lấy stock > 0; false hoặc bỏ trống không lọc tồn kho (không có nghĩa là chỉ lấy hết hàng).
            Không truyền status thì trả cả ACTIVE và INACTIVE. Catalog bán hàng nên truyền status=ACTIVE.
            Phân trang bằng page (bắt đầu 0), size (mặc định 20), sort, ví dụ sort=price,asc;
            không gửi pageable dạng JSON. Kết quả có content, totalElements, totalPages và thông tin trang.
            """)
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trang sản phẩm thỏa các bộ lọc"),
            @ApiResponse(responseCode = "400", description = "Khoảng giá, danh mục hoặc kiểu tham số không hợp lệ")
    })
    @GetMapping
    public ResponseEntity<Page<ProductResponse>> getAllProducts(
            @Parameter(description = "Một phần tên sản phẩm; không phân biệt hoa thường và dấu tiếng Việt, ví dụ ao tìm được Áo", example = "ao")
            @RequestParam(required = false) String keyword,
            @Parameter(description = "Trạng thái so sánh chính xác; bỏ trống không lọc trạng thái", example = "ACTIVE")
            @RequestParam(required = false) String status,
            @Parameter(description = "Các ID danh mục từ GET /api/categories", example = "1,5")
            @RequestParam(required = false) java.util.List<Long> categoryIds,
            @Parameter(hidden = true) @RequestParam(required = false) String categories,
            @Parameter(description = "Giá tối thiểu inclusive, không âm", example = "100000")
            @RequestParam(required = false) BigDecimal minPrice,
            @Parameter(description = "Giá tối đa inclusive, không nhỏ hơn minPrice", example = "500000")
            @RequestParam(required = false) BigDecimal maxPrice,
            @Parameter(description = "true: chỉ sản phẩm còn hàng; false/bỏ trống: không lọc stock", example = "true")
            @RequestParam(required = false) Boolean inStock,
            @ParameterObject Pageable pageable
    ) {
        if (categories != null) throw new com.example.ecommerce.exception.FieldValidationException("VALIDATION_ERROR", "categories", "Dùng categoryIds thay cho categories dạng nhãn.");
        Page<ProductResponse> response = productService.searchProducts(
                keyword, status, categoryIds, minPrice, maxPrice, inStock, pageable);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Ngừng hoạt động sản phẩm", description = """
            ADMIN hoặc PO được phân công danh mục được gọi. Đây là xóa mềm: chuyển status thành INACTIVE, không xóa bản ghi khỏi DB.
            Chỉ thực hiện nếu sản phẩm chưa xuất hiện trong bất kỳ order_item nào, kể cả đơn đã hủy hoặc chưa thanh toán.
            Nếu đã có trong đơn, trả 400 và giữ dữ liệu. Không thay đổi stock, giá hoặc các đơn hàng hiện có.
            Thành công trả HTTP 204 không body; sản phẩm vẫn tra cứu được bằng GET theo ID.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Đã chuyển sản phẩm sang INACTIVE", content = @Content),
            @ApiResponse(responseCode = "400", description = "Sản phẩm đã xuất hiện trong đơn hàng, không được ngừng hoạt động qua API xóa"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm"),
            @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION: dữ liệu sản phẩm vừa được cập nhật")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    public ResponseEntity<Void> deleteProduct(
            @Parameter(description = "ID sản phẩm chưa xuất hiện trong đơn hàng", example = "10") @PathVariable Long id,
            Principal principal){
        productService.deleteProduct(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

}

