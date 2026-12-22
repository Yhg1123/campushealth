// 【后端】【活动海报】处理图片上传与读取，区分登录轮播和校内活动的图片入口。
package cn.campushealth;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import static cn.campushealth.Database.*;
import static cn.campushealth.ApiException.*;

@RestController
@RequestMapping("/api")
public class PosterImageController {
    final PosterService posters;
    final Database db;final AuthService auth;final Path directory;final Semaphore processing=new Semaphore(1);
    public PosterImageController(Database db,AuthService auth,PosterService posters,@Value("${campus.media-root:.runtime/media}") String root){this.posters=posters;this.db=db;this.auth=auth;directory=Path.of(root).toAbsolutePath().normalize().resolve("posters");}
    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/poster-images") public Object upload(@RequestAttribute Actor actor,@RequestParam("file") MultipartFile file) throws IOException {
        actor.require("admin");require(!file.isEmpty()&&file.getSize()<=4*1024*1024,"请选择不超过4MB的JPG或PNG图片。");
        if(!processing.tryAcquire())throw new ApiException(429,"正在处理图片，请稍后再试。");
        Path destination=null;
        try(var input=ImageIO.createImageInputStream(file.getInputStream())){
            var readers=ImageIO.getImageReaders(input);require(readers.hasNext(),"图片无法识别，请使用JPG或PNG。");var reader=readers.next();
            BufferedImage original;
            try{String format=reader.getFormatName();require(format.equalsIgnoreCase("png")||format.equalsIgnoreCase("jpeg"),"仅支持JPG或PNG图片。");reader.setInput(input);int w=reader.getWidth(0),h=reader.getHeight(0);require(w>=64&&h>=64&&w<=8000&&h<=8000&&(long)w*h<=12_000_000,"图片宽高需至少64像素，且总像素不超过1200万。");original=reader.read(0);}finally{reader.dispose();}
            double scale=Math.min(1,2400.0/Math.max(original.getWidth(),original.getHeight()));int width=(int)(original.getWidth()*scale),height=(int)(original.getHeight()*scale);
            BufferedImage clean=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);var g=clean.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,width,height);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(original,0,0,width,height,null);g.dispose();original.flush();
            var output=new ByteArrayOutputStream();ImageIO.write(clean,"jpg",output);clean.flush();byte[] bytes=output.toByteArray();String id=id("PI"),filename=id+".jpg";
            Files.createDirectories(directory);destination=directory.resolve(filename);Files.write(destination,bytes,StandardOpenOption.CREATE_NEW);
            String name=String.valueOf(file.getOriginalFilename()).replaceAll("[\\\\/\\p{Cntrl}]","_");if(name.length()>160)name=name.substring(0,160);
            db.insert("poster_images",map("id",id,"file_name",filename,"original_name",name,"content_type","image/jpeg","byte_size",bytes.length,"width",width,"height",height,"created_by",actor.id(),"created_at",now()));
            auth.audit(actor,"上传活动海报",id);return map("id",id,"url","/api/poster-images/"+id,"width",width,"height",height);
        }catch(ApiException e){if(destination!=null)Files.deleteIfExists(destination);throw e;}catch(Exception e){if(destination!=null)Files.deleteIfExists(destination);throw new ApiException(400,"图片处理失败，请选择有效的JPG或PNG图片。");}finally{processing.release();}
    }
    @GetMapping("/login-banners")
    public Object loginBanners(){return Map.of("banners",posters.loginList(false));}

    @GetMapping("/login-banners/images/{id}")
    public ResponseEntity<byte[]> loginImage(@PathVariable String id) throws IOException {
        if(!posters.publicImage(id))throw new ApiException(404,"海报图片暂不可用。");
        return readImage(id,"no-store");
    }

    @GetMapping("/poster-images/{id}")
    public ResponseEntity<byte[]> image(@RequestAttribute Actor actor,@PathVariable String id) throws IOException {
        return readImage(id,"private, max-age=3600");
    }

    private ResponseEntity<byte[]> readImage(String id,String cacheControl) throws IOException {
        require(id.matches("PI[a-f0-9]{24}"),"图片编号无效。");var row=db.one("SELECT file_name FROM poster_images WHERE id=?",id);Path file=directory.resolve(str(row,"file_name")).normalize();
        if(!file.getParent().equals(directory)||!Files.isRegularFile(file)||Files.isSymbolicLink(file))throw new ApiException(404,"海报图片暂不可用。");
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).header("Cache-Control",cacheControl).body(Files.readAllBytes(file));
    }
}
