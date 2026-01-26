import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;

public class Spritesheet {

    private BufferedImage spritesheet;

    public Spritesheet(String path) {
        try {
            if(path != null) {
                spritesheet = ImageIO.read(getClass().getResource(path));
            }
        } catch (Exception e) {
            System.out.println("Erro ao carregar sprite: " + path);
        }
    }

    public BufferedImage getSprite(int x, int y, int width, int height) {
        if(spritesheet == null) return null;
        return spritesheet.getSubimage(x, y, width, height);
    }

    // --- ESSAS SÃO AS FERRAMENTAS QUE FALTAVAM ---
    public int getWidth() {
        if(spritesheet == null) return 0;
        return spritesheet.getWidth();
    }

    public int getHeight() {
        if(spritesheet == null) return 0;
        return spritesheet.getHeight();
    }
}
