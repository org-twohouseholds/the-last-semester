/*package com.extracreditstudios.thelastsemester.screens.uicore;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.utils.Scaling;

// Szene mit festen Design-Maßen (z.B. 400 x 800), die den Bildschirm füllt.
// Alles darin wird mit EINEM Faktor skaliert und zentriert, die Elemente behalten also auf
// jedem Gerät ihre Lage zueinander. Bei anderem Seitenverhältnis werden die Ränder abgeschnitten.
// Knöpfe und alles, was immer sichtbar sein muss, gehören in ein Overlay am Bildschirmrand.
// Positionen: x von links, y von OBEN gemessen (wie in Figma).
public class SceneView extends WidgetGroup {

    private final Group scene = new Group();
    private final float frameW;
    private final float frameH;

    public SceneView(float frameW, float frameH, Texture background) {
        this.frameW = frameW;
        this.frameH = frameH;

        Image backgroundImage = new Image(background);
        backgroundImage.setScaling(Scaling.stretch);
        backgroundImage.setBounds(0, 0, frameW, frameH);

        scene.setTransform(true);
        scene.addActor(backgroundImage);

        addActor(scene);
        setFillParent(true);
    }

    // liegt vor allem, was vorher hinzugefügt wurde
    public void add(Actor actor) {
        scene.addActor(actor);
    }

    // linke obere Ecke (x, top) und Größe setzen, top von oben gemessen
    public void placeTopLeft(Actor actor, float x, float top, float w, float h) {
        actor.setBounds(x, frameH - (top + h), w, h);
    }

    // Mittelpunkt setzen, der Actor behält seine Größe
    public void placeCentered(Actor actor, float cx, float cyFromTop) {
        actor.setPosition(cx - actor.getWidth() / 2f, frameH - cyFromTop - actor.getHeight() / 2f);
    }

    // wie oben, setzt zusätzlich die Größe
    public void placeCentered(Actor actor, float cx, float cyFromTop, float w, float h) {
        actor.setSize(w, h);
        placeCentered(actor, cx, cyFromTop);
    }

    @Override
    public void layout() {
        float scale = Math.max(getWidth() / frameW, getHeight() / frameH);

        scene.setSize(frameW, frameH);
        scene.setScale(scale);
        scene.setPosition((getWidth() - frameW * scale) / 2f, (getHeight() - frameH * scale) / 2f);
    }
}


 */
package com.extracreditstudios.thelastsemester.screens.uicore;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.utils.Scaling;

// Szene mit festen Design-Maßen (z.B. 400 x 800), die den Bildschirm füllt.
// Der Hintergrund füllt immer den ganzen Bildschirm, bei anderem Seitenverhältnis werden seine
// Ränder abgeschnitten. Der Inhalt (alles, was mit add() dazukommt) wird dagegen mit EINEM Faktor
// so skaliert, dass er immer ganz sichtbar bleibt, und mittig gesetzt. Die Elemente behalten also
// auf jedem Gerät ihre Lage zueinander. Der Inhalt kann bei langen Handys ein Stück vom
// Hintergrund wegrutschen, je weiter er von der Mitte entfernt ist.
// Knöpfe und alles, was immer am Rand sitzen muss, gehören in ein Overlay am Bildschirmrand.
// Positionen: x von links, y von OBEN gemessen (wie in Figma).
public class SceneView extends WidgetGroup {

    private final Image background;
    private final Group scene = new Group();
    private final float frameW;
    private final float frameH;

    public SceneView(float frameW, float frameH, Texture background) {
        this.frameW = frameW;
        this.frameH = frameH;

        this.background = new Image(background);
        this.background.setScaling(Scaling.stretch);

        scene.setTransform(true);
        scene.setSize(frameW, frameH);

        addActor(this.background);
        addActor(scene);
        setFillParent(true);
    }

    // liegt vor allem, was vorher hinzugefügt wurde
    public void add(Actor actor) {
        scene.addActor(actor);
    }

    // linke obere Ecke (x, top) und Größe setzen, top von oben gemessen
    public void placeTopLeft(Actor actor, float x, float top, float w, float h) {
        actor.setBounds(x, frameH - (top + h), w, h);
    }

    // Mittelpunkt setzen, der Actor behält seine Größe
    public void placeCentered(Actor actor, float cx, float cyFromTop) {
        actor.setPosition(cx - actor.getWidth() / 2f, frameH - cyFromTop - actor.getHeight() / 2f);
    }

    // wie oben, setzt zusätzlich die Größe
    public void placeCentered(Actor actor, float cx, float cyFromTop, float w, float h) {
        actor.setSize(w, h);
        placeCentered(actor, cx, cyFromTop);
    }

    @Override
    public void layout() {
        float widthRatio = getWidth() / frameW;
        float heightRatio = getHeight() / frameH;

        // Hintergrund: füllt den Bildschirm, Überstand wird abgeschnitten
        float fill = Math.max(widthRatio, heightRatio);
        background.setSize(frameW * fill, frameH * fill);
        background.setPosition((getWidth() - frameW * fill) / 2f, (getHeight() - frameH * fill) / 2f);

        // Inhalt: passt komplett auf den Bildschirm
        float fit = Math.min(widthRatio, heightRatio);
        scene.setScale(fit);
        scene.setPosition((getWidth() - frameW * fit) / 2f, (getHeight() - frameH * fit) / 2f);
    }
}
