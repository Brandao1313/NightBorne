import javax.swing.JFrame;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import javax.imageio.ImageIO;
import java.util.Random; 
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.BufferedInputStream; 
import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.net.URL;

public class Game extends Canvas implements Runnable, KeyListener {

    public static JFrame frame;
    private boolean isRunning = true;
    public boolean isPaused = false;
    public boolean debugMode = false;
    
    private final int WIDTH = 320;  
    private final int HEIGHT = 180; 
    private final int SCALE = 5;    

    // --- CONFIGURAÇÕES VISUAIS ---
    private final int SPRITE_WIDTH = 260;
    private final int SPRITE_HEIGHT = 150;
    private final double CHAR_SCALE = 2.0; 
    
    // --- CORREÇÃO DEFINITIVA DO CHÃO (JOGAR PARA BAIXO) ---
    // Valores menores = Desenho mais para baixo
    private final int AJUSTE_VISUAL_HERO = 75; // Reduzido de 100 para 75
    private final int AJUSTE_VISUAL_BOSS = 10; // Reduzido de 40 para 10 (pé no chão)

    // IMAGENS GERAIS
    private BufferedImage[] heroIdle, heroRun, heroJump, heroFall, heroHit, heroDeath;
    private BufferedImage[] heroAttack1, heroAttack2, heroAttack3;
    private BufferedImage[] currentAnim; 
    
    // INIMIGOS
    private BufferedImage[] enemyIdle, mageIdle, skeletonWalk, batFly; 
    private BufferedImage[] mageDeath; 
    private BufferedImage[] magmaJump;
    
    private BufferedImage[] bossWalk;
    private BufferedImage bossImage; 
    
    private BufferedImage background1, background2, background3, menuImage; 
    public BufferedImage previewChar; 

    // SOM
    public Sound backgroundMusic;
    public Sound attackSound;

    // ESTADOS
    public String gameState = "MENU"; 
    public String[] menuOptions = {"JOGAR", "COMO JOGAR", "PERSONAGENS", "CRÉDITOS", "SAIR"}; 
    public String[] gameOverOptions = {"TENTAR NOVAMENTE", "TROCAR HERÓI"};
    public int currentOption = 0;
    public int charSelecionado = 0; 
    public String[] nomesChar = {"ASSASSINO", "CAVALEIRO", "GUERREIRA"};

    public ArrayList<Rectangle> plataformas = new ArrayList<>();
    public ArrayList<Particle> particles = new ArrayList<>();

    // JOGADOR
    public int x = 100, y = 500; 
    public int speed = 5;
    public double vspd = 0, gravity = 0.4;
    public int jumpSpeed = -12; 
    public boolean isJumping = false;
    public int dir = 1;
    public boolean right, left, jump, attack; 
    public boolean attackPressed = false;
    public boolean isJumpAttacking = false; 
    public boolean isAttacking = false;
    public int comboCount = 0; 
    public int shockwaveFrames = 0; 
    public Rectangle shockwaveBox = null; 

    public int maxLife = 100;
    public int life = 100;
    public boolean isDamaged = false; 
    public int damageFrames = 0; 
    public boolean isDead = false;

    public int nivel = 1; 
    public int showMessageTime = 0;

    public ArrayList<Inimigo> inimigos = new ArrayList<>();
    public ArrayList<Rectangle> fireballs = new ArrayList<Rectangle>();
    public ArrayList<Integer> fireballsDir = new ArrayList<Integer>();
    public ArrayList<Rectangle> bossShots = new ArrayList<Rectangle>();
    public ArrayList<Integer> bossShotsDir = new ArrayList<Integer>();

    public int frames = 0, index = 0;
    public boolean isMoving = false; 
    public Random rand = new Random(); 

    // CHÃO
    public final int CHAO_FASE_1 = 680; 
    public final int CHAO_FASE_2 = 790; 
    public final int CHAO_BOSS = 750;   

    public int getAlturaTerreno(int xAtual) {
        if (nivel == 4) return CHAO_BOSS;
        if (nivel >= 2) return CHAO_FASE_2; 
        
        int baseHeight = 0;
        if(xAtual < 420) baseHeight = 610; 
        else if(xAtual < 800) baseHeight = 610 - (int)((xAtual - 420) * 0.20); 
        else if(xAtual < 1100) {
            int alturaNoMeio = 610 - (int)((800 - 420) * 0.20); 
            return (alturaNoMeio - (int)((xAtual - 800) * 0.16)) + 80;
        }
        else baseHeight = 485;
        return baseHeight + 80;
    }

    // PARTÍCULAS
    public class Particle {
        public double x, y, dx, dy;
        public int life, maxLife;
        public Color color;
        public int size;
        public Particle(int x, int y, Color c, int life) {
            this.x = x; this.y = y; this.color = c; this.life = life; this.maxLife = life;
            this.dx = (rand.nextGaussian() * 0.5);
            this.dy = (rand.nextGaussian() * 0.5) - 0.5;
            this.size = rand.nextInt(3) + 2;
        }
        public void tick() { x += dx; y += dy; life--; }
        public void render(Graphics g) {
            float alpha = (float)life / maxLife;
            if(alpha < 0) alpha = 0; if(alpha > 1) alpha = 1;
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int)(alpha*255)));
            g.fillRect((int)x, (int)y, size, size);
        }
    }

    // SOM
    public class Sound {
        private Clip clip;
        public Sound(String name) {
            if (name.startsWith("/")) name = name.substring(1);
            String caminhoArquivo = "assets/" + name;
            try {
                File f = new File(caminhoArquivo);
                if (f.exists()) {
                    InputStream is = new BufferedInputStream(new FileInputStream(f));
                    AudioInputStream ais = AudioSystem.getAudioInputStream(is);
                    clip = AudioSystem.getClip();
                    clip.open(ais);
                    try { FloatControl gainControl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN); gainControl.setValue(-10.0f); } catch(Exception e){}
                    System.out.println("✅ SOM CARREGADO: " + caminhoArquivo);
                }
            } catch (Exception e) {}
        }
        public void play() { try { if(clip!=null) { if(clip.isRunning()) clip.stop(); clip.setFramePosition(0); clip.start(); } } catch(Exception e){} }
        public void loop() { try { if(clip!=null) clip.loop(Clip.LOOP_CONTINUOUSLY); } catch(Exception e){} }
    }

    public class Inimigo {
        public int x, y, startY, tipo, vida, maxVida;
        public int cooldown = 0, frame = 0, index = 0;
        public double vspd = 0, velocidade = 1; 
        public boolean dead = false;
        public int deathIndex = 0;
        public int deathFrames = 0;

        public Inimigo(int x, int y, int tipo) {
            this.x = x; this.y = y; this.tipo = tipo;
            // 1=Morte, 2=Mago, 3=Esqueleto, 4=Bat, 5=MAGMA, 99=Boss
            if(tipo == 1) { this.maxVida = 100; this.velocidade = 1.0; } 
            else if(tipo == 2) { this.maxVida = 60; this.velocidade = 0; } 
            else if(tipo == 3) { this.maxVida = 140; this.velocidade = 1.5; } 
            else if(tipo == 4) { this.maxVida = 40; this.velocidade = 3.5; } 
            else if(tipo == 5) { this.maxVida = 150; this.velocidade = 0; } 
            else if(tipo == 99) { this.maxVida = 3000; this.velocidade = 2.0; } 
            this.vida = this.maxVida;
            if(tipo != 99 && tipo != 2 && tipo != 5) this.velocidade += rand.nextDouble(); 
        }
    }

    public Game() {
        System.out.println("--- NIGHTBORNE: FINAL GROUND FIX ---");
        this.addKeyListener(this);
        this.setPreferredSize(new Dimension(WIDTH * SCALE, HEIGHT * SCALE));
        initFrame();
        
        try {
            enemyIdle = carregarPastaInteira("morte", 4);
            if(enemyIdle == null) enemyIdle = carregarPastaInteira("inimigo", 4);
            mageIdle = carregarPastaInteira("mago", 8);
            mageDeath = carregarImagensDireto("assets/death/death_mago"); 
            skeletonWalk = carregarPastaInteira("esqueleto", 4);
            batFly = carregarPastaInteira("bat", 4);
            magmaJump = carregarPastaInteira("magma", 4);
            if(magmaJump == null) magmaJump = enemyIdle; 

            bossWalk = carregarImagensDireto("assets/boss/boss_andando");
            if(bossWalk == null) bossWalk = carregarImagensDireto("assets/boss");
            if(bossWalk == null) bossWalk = enemyIdle; 

            try { background1 = ImageIO.read(getClass().getResource("/assets/Background1.png")); } catch (Exception e) {} 
            if(background1 == null) try { background1 = ImageIO.read(getClass().getResource("/assets/Background.png")); } catch (Exception e) {}
            try { background2 = ImageIO.read(getClass().getResource("/assets/Background2.png")); } catch (Exception e) {}
            
            String[] nomes = { "/assets/Background3.png", "/assets/Backgound 3.png", "/assets/Backgound 3.jpeg", "/assets/background3.png" };
            for(String nome : nomes) {
                if(background3 != null) break;
                try {
                    URL u = getClass().getResource(nome);
                    if(u == null) { File f = new File("."+nome); if(f.exists()) u = f.toURI().toURL(); }
                    if(u != null) background3 = ImageIO.read(u);
                } catch(Exception e){}
            }
            if(background3 == null) background3 = background2; 

            try { menuImage = ImageIO.read(getClass().getResource("/assets/Menu.png")); } catch (Exception e) {}

            backgroundMusic = new Sound("music.wav"); 
            attackSound = new Sound("attack.wav"); 
            if(backgroundMusic != null) backgroundMusic.loop();

        } catch (Exception e) { System.out.println("Erro Geral: " + e); }

        plataformas.add(new Rectangle(220, 460 + 80, 200, 20)); 
        plataformas.add(new Rectangle(850, 340 + 80, 300, 20)); 
        plataformas.add(new Rectangle(1200, 490 + 80, 200, 20)); 
        
        carregarPersonagem(); 
        iniciarNivel(1);
    }

    public BufferedImage[] carregarImagensDireto(String path) {
        File folder = new File(path);
        if(!folder.exists() || !folder.isDirectory()) return null;
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".png"));
        if(files == null || files.length == 0) return null;
        Arrays.sort(files);
        ArrayList<BufferedImage> lista = new ArrayList<>();
        for(File f : files) { try { lista.add(ImageIO.read(f)); } catch(Exception e){} }
        return lista.toArray(new BufferedImage[0]);
    }

    public BufferedImage[] carregarPastaInteira(String nomePasta, int framesDesejados) {
        return carregarImagensDireto("assets/inimigos/" + nomePasta);
    }

    public BufferedImage[] carregarQualquerPNG(String pathPasta) {
        return carregarImagensDireto(pathPasta);
    }

    public void carregarPersonagem() {
        String charBase = "hero"; 
        int fIdle=8, fRun=8, fAttack=4, fJump=2, fFall=2, fHit=3, fDeath=8;

        if (charSelecionado == 0) { charBase = "hero"; } 
        else if (charSelecionado == 1) { charBase = "hero2"; fIdle=4; fRun=6; fAttack=4; fDeath=6; } 
        else if (charSelecionado == 2) { charBase = "hero3"; }

        if(charSelecionado == 0) {
            heroAttack1 = carregarImagensDireto("assets/attacks/hero_attack");
            heroAttack2 = carregarImagensDireto("assets/attacks/hero_attack2");
            heroAttack3 = carregarImagensDireto("assets/attacks/hero_attack3");
            if(heroAttack2 == null) heroAttack2 = heroAttack1;
            if(heroAttack3 == null) heroAttack3 = heroAttack1;
        } 
        else if(charSelecionado == 2) {
             heroAttack1 = carregarImagensDireto("assets/attacks/hero3_attack"); 
        } else {
             heroAttack1 = carregarImagensDireto("assets/attacks/" + charBase + "_attack"); 
        }
        
        if(heroAttack1 == null) heroAttack1 = carregarSequencia("attacks/" + charBase + "_attack", charBase + "_attack", fAttack);

        heroIdle = carregarSequencia("idle", charBase + "_idle", fIdle);
        heroRun = carregarSequencia("run", charBase + "_run", fRun);
        heroJump = carregarSequencia("jump", charBase + "_jump", fJump);
        heroFall = carregarSequencia("jump", charBase + "_fall", fFall); 
        heroHit = carregarSequencia("idle", charBase + "_hit", fHit);
        
        heroDeath = carregarImagensDireto("assets/death/death_" + charBase);
        if(heroDeath == null) heroDeath = heroIdle; 

        if (heroIdle == null && charSelecionado == 2) {
             heroIdle = carregarSequencia("idle/hero3_idle", "hero3_idle", fIdle);
        }

        currentAnim = heroIdle;
        if(heroIdle != null && heroIdle.length > 0) previewChar = heroIdle[0];
        else {
             previewChar = new BufferedImage(SPRITE_WIDTH, SPRITE_HEIGHT, BufferedImage.TYPE_INT_RGB);
             Graphics g = previewChar.getGraphics(); g.setColor(Color.MAGENTA); g.fillRect(0,0,SPRITE_WIDTH, SPRITE_HEIGHT); g.dispose();
             heroIdle = new BufferedImage[]{previewChar}; heroRun = heroIdle; heroAttack1 = heroIdle;
        }
    }

    public BufferedImage[] carregarSequencia(String pastaCategoria, String nomeBase, int qtdFrames) {
        ArrayList<BufferedImage> lista = new ArrayList<>();
        String[] prefixos = { "assets/" + pastaCategoria + "/", "assets/" + pastaCategoria + "/" + nomeBase + "/" };
        for (String prefixo : prefixos) {
            lista.clear();
            boolean achou = false;
            for (int i = 1; i <= qtdFrames; i++) {
                String[] formatos = { prefixo + nomeBase + i + ".png", prefixo + nomeBase + "_" + i + ".png", prefixo + nomeBase + "k" + i + ".png" };
                for(String f : formatos) {
                    BufferedImage img = carregarImagemUnica(f);
                    if(img != null) { lista.add(img); achou = true; break; }
                }
            }
            if (achou && lista.size() > 0) return lista.toArray(new BufferedImage[0]);
        }
        return null;
    }

    public BufferedImage carregarImagemUnica(String path) {
        try {
            File f = new File(path);
            if(f.exists()) return ImageIO.read(f);
            URL url = getClass().getResource("/" + path);
            if(url != null) return ImageIO.read(url);
            return null;
        } catch (Exception e) { return null; }
    }

    public BufferedImage safeSprite(Spritesheet sheet, int x, int y, int w, int h) {
        try {
            if (sheet == null || sheet.getWidth() == 0) return null;
            BufferedImage cleanFrame = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics g = cleanFrame.getGraphics();
            g.drawImage(sheet.getSprite(x, y, w, h), 0, 0, null);
            g.dispose();
            return cleanFrame;
        } catch (Exception e) { return null; }
    }

    public void initFrame() {
        frame = new JFrame("NightBorne");
        frame.add(this);
        frame.setResizable(false);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }

    public synchronized void start() { new Thread(this).start(); }
    
    public void run() {
        this.requestFocus();
        long lastTime = System.nanoTime();
        double amountOfTicks = 60.0;
        double ns = 1000000000 / amountOfTicks;
        double delta = 0;
        while (isRunning) {
            long now = System.nanoTime();
            delta += (now - lastTime) / ns;
            lastTime = now;
            if (delta >= 1) { tick(); render(); delta--; }
        }
    }

    public void iniciarNivel(int n) {
        nivel = n;
        inimigos.clear(); fireballs.clear(); fireballsDir.clear(); 
        bossShots.clear(); bossShotsDir.clear();
        x = 100; vspd = 0; isDead = false;
        y = getAlturaTerreno(x) - 100; 
        isJumpAttacking = false; isAttacking = false;
        currentAnim = heroIdle; 
        life = 100;
        comboCount = 0;

        if(n == 1) { 
            inimigos.add(new Inimigo(800, 600 + 80, 3)); 
            inimigos.add(new Inimigo(1300, 500 + 80, 3)); 
        }
        else if(n == 2) { 
            int chao = CHAO_FASE_2; 
            inimigos.add(new Inimigo(600, chao, 4)); 
            inimigos.add(new Inimigo(1000, chao, 1)); 
            inimigos.add(new Inimigo(1200, chao, 5)); 
        }
        else if(n == 3) { 
            int chao = CHAO_FASE_2;
            inimigos.add(new Inimigo(500, chao, 2)); 
            inimigos.add(new Inimigo(900, chao, 3)); 
            inimigos.add(new Inimigo(1400, chao, 5)); 
        }
        else if(n == 4) { 
             int chaoBoss = CHAO_BOSS;
             inimigos.add(new Inimigo(1100, chaoBoss, 99)); 
             inimigos.add(new Inimigo(500, chaoBoss, 3)); 
             inimigos.add(new Inimigo(1400, chaoBoss, 3)); 
             inimigos.add(new Inimigo(900, chaoBoss, 2)); 
             inimigos.add(new Inimigo(700, chaoBoss, 5)); 
        }
    }

    public void tick() {
        if(rand.nextInt(100) < 10) {
            int px = rand.nextInt(WIDTH * SCALE);
            int py = rand.nextInt(HEIGHT * SCALE);
            Color c = new Color(200, 200, 255);
            if(gameState.equals("GAME") && nivel == 4) c = new Color(255, 100, 100);
            particles.add(new Particle(px, py, c, 100 + rand.nextInt(100)));
        }
        for(int i = 0; i < particles.size(); i++) {
            particles.get(i).tick();
            if(particles.get(i).life <= 0) { particles.remove(i); i--; }
        }

        if(gameState.equals("MENU") || gameState.equals("CREDITS") || gameState.equals("INSTRUCTIONS") || gameState.equals("CHAR_SELECT") || gameState.equals("GAME_OVER")) return;
        if(isPaused) return;

        if(life <= 0) {
            if(!isDead) { isDead = true; index = 0; frames = 0; currentAnim = heroDeath; }
            if(currentAnim != null) {
                frames++;
                if(frames > 10) { 
                    frames = 0; 
                    if(index < currentAnim.length - 1) index++;
                    else gameState = "GAME_OVER";
                }
            } else { gameState = "GAME_OVER"; }
            return;
        }

        if(isDamaged) { 
            damageFrames++; 
            if(damageFrames == 60) { isDamaged = false; damageFrames = 0; } 
        }

        if(attack && !attackPressed) {
            attackPressed = true; 
            if(!isAttacking) {
                isAttacking = true;
                if(charSelecionado == 0) {
                    comboCount++;
                    if(comboCount > 3) comboCount = 1;
                    if(comboCount == 1) currentAnim = heroAttack1;
                    else if(comboCount == 2) currentAnim = heroAttack2;
                    else if(comboCount == 3) currentAnim = heroAttack3;
                } else {
                    currentAnim = heroAttack1; 
                }
                index = 0; frames = 0;
                if(attackSound != null) attackSound.play();
            }
        }

        isMoving = false; 
        if(right) { x += speed; dir = 1; isMoving = true; } 
        else if(left) { x -= speed; dir = -1; isMoving = true; }

        if(jump) { if(!isJumping) { vspd = jumpSpeed; isJumping = true; } }
        y += vspd; 
        vspd += gravity;

        int alturaChaoAtual = getAlturaTerreno(x);
        boolean emPlataforma = false;
        if(vspd >= 0) { 
            for(Rectangle plat : plataformas) {
                if(x + 40 > plat.x && x < plat.x + plat.width && y + 80 >= plat.y && y + 80 <= plat.y + 25) {
                    y = plat.y - 80; vspd = 0; isJumping = false; emPlataforma = true;
                }
            }
        }

        if(!emPlataforma) {
            if(y >= alturaChaoAtual) { y = alturaChaoAtual; vspd = 0; isJumping = false; }
        }
        
        if(isAttacking && currentAnim != null && index >= 0 && index <= 3) {
            checarAtaqueNormalEmTodos();
        }

        frames++; 
        
        if(isAttacking) {
            int maxFrames = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 5) { 
                frames = 0; index++; 
                if(index >= maxFrames) { 
                    index = 0; isAttacking = false; 
                    if(charSelecionado != 0) comboCount = 0; 
                } 
            }
        } 
        else if(isJumping) {
            comboCount = 0; 
            if(vspd < 0 && heroJump != null) currentAnim = heroJump;
            else if(vspd > 0 && heroFall != null) currentAnim = heroFall;
            else if(heroIdle != null) currentAnim = heroIdle;
            int maxFrames = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 10) { frames = 0; index++; if(index >= maxFrames) index=0; }
        } 
        else if(isMoving) {
            comboCount = 0; 
            currentAnim = heroRun; 
            int maxFrames = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 5) { frames = 0; index++; if(index >= maxFrames) index = 0; }
        } 
        else {
            currentAnim = heroIdle;
            int maxFrames = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 10) { frames = 0; index++; if(index >= maxFrames) index = 0; }
        }
        
        if(currentAnim == null) currentAnim = heroIdle; 
        if(currentAnim != null && index >= currentAnim.length) index = 0;

        for(int i = 0; i < inimigos.size(); i++) {
            Inimigo en = inimigos.get(i); 
            
            if(en.dead) {
                en.deathFrames++;
                if(en.deathFrames > 5) {
                    en.deathFrames = 0;
                    en.deathIndex++;
                    int maxDeathFrames = 0;
                    if(en.tipo == 2 && mageDeath != null) maxDeathFrames = mageDeath.length;
                    if(en.deathIndex >= maxDeathFrames) {
                        inimigos.remove(i);
                        i--;
                    }
                }
                continue; 
            }

            if(en.tipo == 5) {
                if(en.y >= getAlturaTerreno(en.x)) {
                    en.cooldown++;
                    if(en.cooldown > 60) {
                        en.cooldown = 0;
                        en.vspd = -12; 
                    }
                } else {
                    if(x < en.x) en.x -= 3; else en.x += 3;
                }
                en.y += en.vspd; en.vspd += gravity;
                int chaoInimigo = getAlturaTerreno(en.x);
                if(en.y >= chaoInimigo) { en.y = chaoInimigo; en.vspd = 0; }
                checarDanoNoPlayer(new Rectangle(en.x, en.y-60, 80, 80), 15);
            }

            else if(en.tipo == 99) {
                en.cooldown++;
                if(en.cooldown > 80) {
                    en.cooldown = 0;
                    bossShots.add(new Rectangle(en.x, en.y - 100, 80, 30)); 
                    if(x < en.x) bossShotsDir.add(-1); else bossShotsDir.add(1);
                }
                en.frame++;
                if(en.frame > 10) { en.frame = 0; en.index++; if(bossWalk != null && en.index >= bossWalk.length) en.index = 0; }
            }

            if(en.tipo != 5 && (en.tipo == 1 || en.tipo == 3 || en.tipo == 99)) { 
                if(x < en.x) en.x -= en.velocidade; else if(x > en.x) en.x += en.velocidade;
                en.y += en.vspd; en.vspd += gravity;
                int chaoInimigo = getAlturaTerreno(en.x);
                if(en.y >= chaoInimigo) { en.y = chaoInimigo; en.vspd = 0; }
                int damage = (en.tipo == 99) ? 25 : 10;
                int hitboxW = (en.tipo == 99) ? 250 : 90; 
                checarDanoNoPlayer(new Rectangle(en.x+40, en.y-90, hitboxW, 110), damage); 
            }
            else if(en.tipo == 2) { 
                en.y = getAlturaTerreno(en.x); en.cooldown++;
                if(en.cooldown > 150) { en.cooldown = 0; fireballs.add(new Rectangle(en.x + 20, en.y - 70, 40, 40)); fireballsDir.add(x < en.x ? -1 : 1); }
                checarDanoNoPlayer(new Rectangle(en.x+50, en.y-90, 90, 110), 10);
            }
            else if(en.tipo == 4) { 
                if(x < en.x) en.x -= en.velocidade; else if(x > en.x) en.x += en.velocidade;
                if((y - 120) < en.y) en.y -= 2; else if((y - 120) > en.y) en.y += 2; 
                checarDanoNoPlayer(new Rectangle(en.x, en.y, 80, 80), 5);
            }
            
            if(en.tipo != 99 && en.tipo != 5) {
                en.frame++; 
                if(en.frame > 10) { en.frame = 0; en.index++; 
                    int maxFrame = 1;
                    if(en.tipo == 1 && enemyIdle != null) maxFrame = enemyIdle.length;
                    if(en.tipo == 2 && mageIdle != null) maxFrame = mageIdle.length;
                    if(en.tipo == 3 && skeletonWalk != null) maxFrame = skeletonWalk.length;
                    if(en.tipo == 4 && batFly != null) maxFrame = batFly.length;
                    if(en.index >= maxFrame) en.index=0;
                }
            }
        }

        if(inimigos.isEmpty()) { 
            showMessageTime++; 
            if(showMessageTime > 100) { 
                showMessageTime = 0; 
                if(nivel < 4) iniciarNivel(nivel + 1); 
                else if(nivel == 4) { life = 100; nivel = 5; } 
            } 
        }

        for(int i = 0; i < fireballs.size(); i++) {
            Rectangle tiro = fireballs.get(i); tiro.x += (7 * fireballsDir.get(i));
            if(tiro.x < -100 || tiro.x > 1500) { fireballs.remove(i); fireballsDir.remove(i); i--; } else { checarDanoNoPlayer(tiro, 15); }
        }

        for(int i = 0; i < bossShots.size(); i++) {
            Rectangle tiro = bossShots.get(i); 
            tiro.x += (12 * bossShotsDir.get(i)); 
            if(tiro.x < -100 || tiro.x > 1500) { bossShots.remove(i); bossShotsDir.remove(i); i--; } 
            else { checarDanoNoPlayer(tiro, 30); }
        }
    }

    public void checarDanoNoPlayer(Rectangle hitboxInimigo, int dano) {
        if(isDamaged || life <= 0) return; 
        Rectangle playerBox = new Rectangle(x + 130, y - 120, 110, 150); 
        if(playerBox.intersects(hitboxInimigo)) { 
            life -= dano; 
            isDamaged = true; 
            if(heroHit != null) { currentAnim = heroHit; index = 0; frames = 0; }
        }
    }

    public void checarAtaqueNormalEmTodos() {
        int range = 250; 
        Rectangle ataqueBox = new Rectangle(x + (dir == 1 ? 70 : -180), y - 110, range, 150); 
        if(debugMode) { shockwaveBox = ataqueBox; shockwaveFrames = 5; }
        aplicarDano(ataqueBox, 25); 
    }

    public void aplicarDano(Rectangle areaDeDano, int dano) {
        for(int i = 0; i < inimigos.size(); i++) {
            Inimigo en = inimigos.get(i); 
            if(en.dead) continue;

            Rectangle inimigoBox;
            if(en.tipo == 99) inimigoBox = new Rectangle(en.x + 80, en.y - 180, 220, 280); 
            else inimigoBox = new Rectangle(en.x + 50, en.y - 90, 110, 140); 

            if(areaDeDano.intersects(inimigoBox)) { 
                en.vida -= dano; 
                if(en.tipo != 99) { if(x < en.x) en.x += 30; else en.x -= 30; }
                
                if(en.vida <= 0) { 
                    if(en.tipo == 2 && mageDeath != null) {
                        en.dead = true; 
                        en.deathIndex = 0;
                        en.deathFrames = 0;
                    } else {
                        inimigos.remove(i); 
                        i--; 
                    }
                } 
            }
        }
    }

    public void render() {
        BufferStrategy bs = this.getBufferStrategy();
        if (bs == null) { this.createBufferStrategy(3); return; }
        Graphics g = bs.getDrawGraphics();
        g.setColor(new Color(10, 10, 20)); g.fillRect(0, 0, WIDTH * SCALE, HEIGHT * SCALE);

        if(gameState.equals("MENU")) {
            if(menuImage != null) g.drawImage(menuImage, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            else { g.setColor(new Color(50, 20, 20)); g.fillRect(0, 0, WIDTH*SCALE, HEIGHT*SCALE); }
            
            for(Particle p : particles) p.render(g);
            
            g.setFont(new Font("Arial", Font.BOLD, 30));
            int[] yPos = {330, 390, 450, 510, 570}; 
            for(int i = 0; i < menuOptions.length; i++) {
                String texto = menuOptions[i];
                Color corTexto = Color.WHITE; 
                if(i == currentOption) { corTexto = new Color(255, 255, 0); texto = "> " + texto + " <"; }
                g.setColor(Color.BLACK); drawCenteredString(g, texto, WIDTH * SCALE + 2, yPos[i] + 2);
                g.setColor(corTexto); drawCenteredString(g, texto, WIDTH * SCALE, yPos[i]);
            }
        }
        else if(gameState.equals("GAME_OVER")) {
            g.setColor(Color.BLACK); g.fillRect(0, 0, WIDTH*SCALE, HEIGHT*SCALE);
            g.setFont(new Font("Arial", Font.BOLD, 50)); g.setColor(Color.RED);
            drawCenteredString(g, "VOCÊ MORREU", WIDTH*SCALE, 200);
            
            for(Particle p : particles) p.render(g);

            g.setFont(new Font("Arial", Font.BOLD, 30));
            int[] yPos = {400, 460};
            for(int i = 0; i < gameOverOptions.length; i++) {
                String texto = gameOverOptions[i];
                Color corTexto = Color.WHITE;
                if(i == currentOption) { corTexto = Color.YELLOW; texto = "> " + texto + " <"; }
                g.setColor(corTexto);
                drawCenteredString(g, texto, WIDTH * SCALE, yPos[i]);
            }
        }
        else if(gameState.equals("INSTRUCTIONS")) {
            g.setColor(new Color(0, 0, 0, 220)); g.fillRect(0, 0, WIDTH*SCALE, HEIGHT*SCALE);
            g.setColor(Color.YELLOW); g.setFont(new Font("Arial", Font.BOLD, 40));
            drawCenteredString(g, "COMO JOGAR", WIDTH*SCALE, 100);
            g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 25));
            drawCenteredString(g, "W / CIMA    :  PULAR", WIDTH*SCALE, 250);
            drawCenteredString(g, "A / D       :  ANDAR", WIDTH*SCALE, 300);
            drawCenteredString(g, "Q / E       :  ATACAR (Combo com Hero)", WIDTH*SCALE, 350);
            drawCenteredString(g, "ESPAÇO      :  PAUSAR", WIDTH*SCALE, 400);
            g.setColor(Color.CYAN); g.setFont(new Font("Arial", Font.PLAIN, 20));
            drawCenteredString(g, "Pressione ENTER para voltar", WIDTH*SCALE, 500);
        }
        else if(gameState.equals("CREDITS")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
            g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 30)); g.drawString("CRÉDITOS", 100, 100);
            g.setFont(new Font("Arial", Font.PLAIN, 25)); g.setColor(Color.CYAN); g.drawString("Desenvolvido por:", 100, 150);
            g.setColor(Color.WHITE); g.drawString("Anderson Brandao", 100, 200); g.drawString("Fernanda Vogado", 100, 240);
            g.setColor(Color.YELLOW); g.setFont(new Font("Arial", Font.BOLD, 20)); g.drawString("Pressione ENTER para voltar", 100, 400);
        }
        else if(gameState.equals("CHAR_SELECT")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
            g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 30)); 
            drawCenteredString(g, "ESCOLHA SEU HERÓI", WIDTH * SCALE, 100);
            if(previewChar != null) g.drawImage(previewChar, WIDTH*SCALE/2 - 130, 120, 260, 150, null);
            else { g.setColor(Color.RED); g.drawRect(WIDTH*SCALE/2 - 50, 250, 100, 100); }
            g.setFont(new Font("Arial", Font.BOLD, 40)); g.setColor(Color.YELLOW);
            drawCenteredString(g, "< " + nomesChar[charSelecionado] + " >", WIDTH*SCALE, 480);
            g.setFont(new Font("Arial", Font.PLAIN, 20)); g.setColor(Color.WHITE);
            drawCenteredString(g, "Pressione ENTER para confirmar", WIDTH*SCALE, 530);
        }
        else if(gameState.equals("GAME")) {
            if(nivel == 1) { if(background1 != null) g.drawImage(background1, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null); } 
            else if(nivel == 2 || nivel == 3) { if(background2 != null) g.drawImage(background2, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null); } 
            else if(nivel == 4) { if(background3 != null) g.drawImage(background3, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null); } 
            else {
                g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
                g.setColor(Color.YELLOW); g.setFont(new Font("Arial", Font.BOLD, 50)); 
                drawCenteredString(g, "VITÓRIA LENDÁRIA!", WIDTH*SCALE, HEIGHT*SCALE/2);
                g.setFont(new Font("Arial", Font.PLAIN, 20)); g.setColor(Color.WHITE);
                drawCenteredString(g, "Pressione Enter para reiniciar", WIDTH*SCALE, HEIGHT*SCALE/2 + 60);
            }

            for(Particle p : particles) p.render(g);

            if(nivel <= 4) {
                Inimigo bossAtual = null;
                for(Inimigo en : inimigos) {
                    BufferedImage sprite = null; int drawX = en.x, drawY = en.y; 
                    
                    int wDraw = (int)(SPRITE_WIDTH * CHAR_SCALE); 
                    int hDraw = (int)(SPRITE_HEIGHT * CHAR_SCALE); 
                    
                    // --- AJUSTE VISUAL DO BOSS (FÍSICA SEPARADA) ---
                    int offY = AJUSTE_VISUAL_HERO; 
                    if(en.tipo == 99) offY = AJUSTE_VISUAL_BOSS; // Boss usa 10 em vez de 75

                    if(en.dead) { 
                        if(en.tipo == 2 && mageDeath != null && en.deathIndex < mageDeath.length) {
                            sprite = mageDeath[en.deathIndex];
                        }
                    } else {
                        if(en.tipo == 1) { if(enemyIdle != null && en.index < enemyIdle.length) sprite = enemyIdle[en.index]; } 
                        else if(en.tipo == 2) { if(mageIdle != null && en.index < mageIdle.length) sprite = mageIdle[en.index]; } 
                        else if(en.tipo == 3) { if(skeletonWalk != null && en.index < skeletonWalk.length) sprite = skeletonWalk[en.index]; } 
                        else if(en.tipo == 4) { if(batFly != null && en.index < batFly.length) sprite = batFly[en.index]; offY = 120; } 
                        else if(en.tipo == 5) { 
                            if(magmaJump != null) sprite = magmaJump[0]; 
                        }
                        else if(en.tipo == 99) { 
                            bossAtual = en;
                            if(bossWalk != null && en.index < bossWalk.length) sprite = bossWalk[en.index];
                            else if(bossImage != null) sprite = bossImage; 
                            wDraw = (int)(SPRITE_WIDTH * 2.2); hDraw = (int)(SPRITE_HEIGHT * 2.2); 
                        }
                    }

                    if(sprite != null) { 
                        if(x < en.x) g.drawImage(sprite, drawX, drawY - offY, wDraw, hDraw, null); 
                        else g.drawImage(sprite, drawX + wDraw, drawY - offY, -wDraw, hDraw, null); 
                    } 
                    
                    if(en.tipo == 5) {
                        g.setColor(Color.BLACK); g.fillRect(en.x + 20, en.y - 120, 50, 5);
                        g.setColor(Color.ORANGE); g.fillRect(en.x + 20, en.y - 120, (int)(50 * (en.vida/(double)en.maxVida)), 5);
                    }
                }

                g.setColor(Color.ORANGE); for(Rectangle tiro : fireballs) g.fillOval(tiro.x, tiro.y, tiro.width, tiro.height);
                g.setColor(Color.LIGHT_GRAY); 
                for(Rectangle tiro : bossShots) { g.fillRect(tiro.x, tiro.y, tiro.width, tiro.height); g.setColor(Color.WHITE); g.drawRect(tiro.x, tiro.y, tiro.width, tiro.height); g.setColor(Color.LIGHT_GRAY); }

                BufferedImage spriteDraw = null;
                if(currentAnim != null && index < currentAnim.length) { spriteDraw = currentAnim[index]; }
                else if(currentAnim != null && currentAnim.length > 0) { spriteDraw = currentAnim[0]; }
                
                if(spriteDraw != null) { 
                    int wChar = (int)(SPRITE_WIDTH * CHAR_SCALE); 
                    int hChar = (int)(SPRITE_HEIGHT * CHAR_SCALE); 
                    int offY = AJUSTE_VISUAL_HERO; 
                    int offX = 125; 
                    
                    if(isDamaged && damageFrames % 10 < 5) { } else {
                        if(dir == 1) g.drawImage(spriteDraw, x - offX, y - offY, wChar, hChar, null); 
                        else g.drawImage(spriteDraw, x + offX + 40, y - offY, -wChar, hChar, null); 
                    }
                } 
                else { g.setColor(Color.RED); g.fillRect(x, y-60, 60, 80); }

                if(debugMode && shockwaveBox != null && shockwaveFrames > 0) {
                       g.setColor(new Color(255,0,0,100)); g.fillRect(shockwaveBox.x, shockwaveBox.y, shockwaveBox.width, shockwaveBox.height); shockwaveFrames--;
                }

                if(life > 0) {
                    g.setColor(Color.BLACK); g.fillRect(18, 18, 204, 24); g.setColor(Color.RED); g.fillRect(20, 20, 200, 20); g.setColor(Color.GREEN); g.fillRect(20, 20, life * 2, 20);
                    g.setFont(new Font("Arial", Font.BOLD, 20)); g.setColor(Color.WHITE); g.drawString("Fase: " + nivel, 20, 65);
                }

                if(bossAtual != null) {
                    g.setColor(Color.BLACK); g.fillRect(WIDTH*SCALE/2 - 200, 50, 400, 30);
                    g.setColor(Color.RED); g.fillRect(WIDTH*SCALE/2 - 200, 50, (int)(400 * (bossAtual.vida / (double)bossAtual.maxVida)), 30);
                    g.setColor(Color.WHITE); g.drawRect(WIDTH*SCALE/2 - 200, 50, 400, 30);
                    drawCenteredString(g, "CHEFE FINAL", WIDTH*SCALE, 45);
                }

                if(isPaused) {
                    g.setColor(new Color(0,0,0,150)); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
                    g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 50));
                    drawCenteredString(g, "PAUSADO", WIDTH*SCALE, HEIGHT*SCALE/2);
                }

                if(showMessageTime > 0) { 
                    g.setFont(new Font("Arial", Font.BOLD, 40)); g.setColor(Color.WHITE); 
                    if(nivel == 4) drawCenteredString(g, "BOSS FINAL!", WIDTH*SCALE, HEIGHT*SCALE/2);
                    else drawCenteredString(g, "Fase " + nivel + " - Vida Restaurada!", WIDTH*SCALE, HEIGHT*SCALE/2);
                }
            }
        }

        g.dispose();
        bs.show();
    }

    public void drawCenteredString(Graphics g, String text, int width, int y) {
        FontMetrics metrics = g.getFontMetrics(g.getFont());
        int x = (width - metrics.stringWidth(text)) / 2;
        g.drawString(text, x, y);
    }

    public void keyPressed(KeyEvent e) {
        if(gameState.equals("MENU")) {
            if(e.getKeyCode() == KeyEvent.VK_DOWN || e.getKeyCode() == KeyEvent.VK_S) { currentOption++; if(currentOption >= menuOptions.length) currentOption = 0; }
            if(e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_W) { currentOption--; if(currentOption < 0) currentOption = menuOptions.length - 1; }
        }
        else if(gameState.equals("GAME_OVER")) {
            if(e.getKeyCode() == KeyEvent.VK_DOWN || e.getKeyCode() == KeyEvent.VK_S) { currentOption++; if(currentOption >= gameOverOptions.length) currentOption = 0; }
            if(e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_W) { currentOption--; if(currentOption < 0) currentOption = gameOverOptions.length - 1; }
        }
        else if(gameState.equals("CHAR_SELECT")) {
            if(e.getKeyCode() == KeyEvent.VK_RIGHT || e.getKeyCode() == KeyEvent.VK_D) { charSelecionado++; if(charSelecionado>2) charSelecionado=0; carregarPersonagem(); }
            if(e.getKeyCode() == KeyEvent.VK_LEFT || e.getKeyCode() == KeyEvent.VK_A) { charSelecionado--; if(charSelecionado<0) charSelecionado=2; carregarPersonagem(); }
        }
        else if(gameState.equals("GAME")) {
            if(e.getKeyCode() == KeyEvent.VK_SPACE) isPaused = !isPaused; 
            if(isPaused) return;
            if(e.getKeyCode() == KeyEvent.VK_D || e.getKeyCode() == KeyEvent.VK_RIGHT) right = true;
            else if(e.getKeyCode() == KeyEvent.VK_A || e.getKeyCode() == KeyEvent.VK_LEFT) left = true;
            else if(e.getKeyCode() == KeyEvent.VK_W || e.getKeyCode() == KeyEvent.VK_UP) jump = true; 
            else if(e.getKeyCode() == KeyEvent.VK_E || e.getKeyCode() == KeyEvent.VK_Q) attack = true;
        }
    }

    public void keyReleased(KeyEvent e) {
        if(gameState.equals("MENU")) {
            if(e.getKeyCode() == KeyEvent.VK_ENTER) {
                if(currentOption == 0) { nivel=1; life=100; iniciarNivel(1); gameState = "GAME"; } 
                else if(currentOption == 1) gameState = "INSTRUCTIONS"; 
                else if(currentOption == 2) gameState = "CHAR_SELECT";
                else if(currentOption == 3) gameState = "CREDITS";
                else if(currentOption == 4) System.exit(0); 
            }
        }
        else if(gameState.equals("GAME_OVER")) {
            if(e.getKeyCode() == KeyEvent.VK_ENTER) {
                if(currentOption == 0) { nivel=1; life=100; isDead=false; isRunning=true; iniciarNivel(1); gameState = "GAME"; } 
                else if(currentOption == 1) { gameState = "CHAR_SELECT"; }
            }
        }
        else if(gameState.equals("CHAR_SELECT") || gameState.equals("CREDITS") || gameState.equals("INSTRUCTIONS")) {
            if(e.getKeyCode() == KeyEvent.VK_ENTER) { gameState = "MENU"; }
        }
        else if(gameState.equals("GAME")) {
            if(e.getKeyCode() == KeyEvent.VK_D || e.getKeyCode() == KeyEvent.VK_RIGHT) right = false;
            else if(e.getKeyCode() == KeyEvent.VK_A || e.getKeyCode() == KeyEvent.VK_LEFT) left = false;
            else if(e.getKeyCode() == KeyEvent.VK_W || e.getKeyCode() == KeyEvent.VK_UP) jump = false;
            else if(e.getKeyCode() == KeyEvent.VK_E || e.getKeyCode() == KeyEvent.VK_Q) { attack = false; attackPressed = false; } 
            if(life <= 0 && nivel == 5) { if(e.getKeyCode() == KeyEvent.VK_ENTER) { iniciarNivel(1); life=100; gameState="GAME"; } }
        }
    }
    public void keyTyped(KeyEvent e) {}
    public static void main(String[] args) { new Game().start(); }
}