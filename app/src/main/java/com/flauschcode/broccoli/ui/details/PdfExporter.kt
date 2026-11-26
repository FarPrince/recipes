package com.flauschcode.broccoli.ui.details

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.recipe.Recipe
import com.flauschcode.broccoli.recipe.images.RecipeImageService
import com.flauschcode.broccoli.recipe.ingredients.ScaledQuantityBuilder
import com.flauschcode.broccoli.recipe.sections.RecipeLine
import com.flauschcode.broccoli.recipe.sections.RecipeSections
import java.io.OutputStream

/** A printable A4 PDF of a recipe, with section headers, drawn as text (selectable, small). */
class PdfExporter(private val context: Context, private val images: RecipeImageService, private val scaler: ScaledQuantityBuilder) {

    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 48f
    private val contentWidth = (pageWidth - 2 * margin).toInt()

    private val title = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 22f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = Color.BLACK }
    private val heading = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 14f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = Color.rgb(0x2E, 0x6B, 0x30) }
    private val sub = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 11.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = Color.DKGRAY }
    private val body = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; color = Color.BLACK }
    private val meta = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.GRAY }

    private lateinit var doc: PdfDocument
    private var page: PdfDocument.Page? = null
    private var y = 0f
    private var pageNumber = 0

    fun write(recipe: Recipe, scale: Float, out: OutputStream) {
        doc = PdfDocument()
        newPage()

        if (recipe.imageName.isNotEmpty()) {
            images.findImage(recipe.imageName).takeIf { it.exists() }?.let { file ->
                BitmapFactory.decodeFile(file.path)?.let { bmp ->
                    val h = contentWidth * 0.5f
                    val src = cropTo(bmp.width, bmp.height, contentWidth / h)
                    canvas().drawBitmap(bmp, src, RectF(margin, y, margin + contentWidth, y + h), null)
                    y += h + 16f
                    bmp.recycle()
                }
            }
        }

        text(recipe.title, title, after = 6f)
        val facts = listOfNotNull(
            recipe.servings.takeIf { it.isNotBlank() }?.let { context.getString(R.string.servings) + ": " + it + if (scale != 1f) " (×${"%.2f".format(scale).trimEnd('0').trimEnd('.')})" else "" },
            recipe.preparationTime.takeIf { it.isNotBlank() }?.let { context.getString(R.string.preparation_time) + ": " + it },
            recipe.source.takeIf { it.isNotBlank() }?.let { context.getString(R.string.source) + ": " + it },
        )
        if (facts.isNotEmpty()) text(facts.joinToString("   ·   "), meta, after = 10f)
        if (recipe.description.isNotBlank()) text(recipe.description, body, after = 8f)

        val ingredients = RecipeSections.ingredientLines(recipe.ingredients)
        if (ingredients.isNotEmpty()) {
            text(context.getString(R.string.ingredients), heading, before = 10f, after = 4f)
            for (line in ingredients) when (line) {
                is RecipeLine.Header -> text(line.title, sub, before = 6f, after = 2f)
                is RecipeLine.IngredientItem -> {
                    val q = line.ingredient.quantity.let { if (scale != 1f && it.isNotEmpty()) scaler.from(it, scale) else it }.trim()
                    text("•  " + listOf(q, line.ingredient.text.trim()).filter { it.isNotEmpty() }.joinToString(" "), body, after = 2f)
                }
                else -> {}
            }
        }

        val directions = RecipeSections.directionLines(recipe.directions)
        if (directions.isNotEmpty()) {
            text(context.getString(R.string.directions), heading, before = 12f, after = 4f)
            for (line in directions) when (line) {
                is RecipeLine.Header -> text(line.title, sub, before = 6f, after = 2f)
                is RecipeLine.Step -> text("${line.direction.position}.  ${line.direction.text}", body, after = 5f)
                else -> {}
            }
        }

        if (recipe.nutritionalValues.isNotBlank()) {
            text(context.getString(R.string.nutritional_values), heading, before = 12f, after = 4f)
            text(recipe.nutritionalValues, body)
        }
        if (recipe.notes.isNotBlank()) {
            text(context.getString(R.string.notes), heading, before = 12f, after = 4f)
            text(recipe.notes, body)
        }

        page?.let { doc.finishPage(it) }
        doc.writeTo(out)
        doc.close()
    }

    private fun canvas(): Canvas = page!!.canvas

    private fun newPage() {
        page?.let { doc.finishPage(it) }
        pageNumber++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        y = margin
    }

    /** Draws [s] line by line, starting new pages as needed. */
    private fun text(s: String, paint: TextPaint, before: Float = 0f, after: Float = 0f) {
        y += before
        val layout = StaticLayout.Builder.obtain(s, 0, s.length, paint, contentWidth).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        for (line in 0 until layout.lineCount) {
            val h = (layout.getLineBottom(line) - layout.getLineTop(line)).toFloat()
            if (y + h > pageHeight - margin) newPage()
            val c = canvas()
            c.save()
            c.translate(margin, y - layout.getLineTop(line))
            c.clipRect(0f, layout.getLineTop(line).toFloat(), contentWidth.toFloat(), layout.getLineBottom(line).toFloat())
            layout.draw(c)
            c.restore()
            y += h
        }
        y += after
    }

    private fun cropTo(w: Int, h: Int, ratio: Float): Rect {
        return if (w.toFloat() / h > ratio) {
            val cw = (h * ratio).toInt(); Rect((w - cw) / 2, 0, (w + cw) / 2, h)
        } else {
            val ch = (w / ratio).toInt(); Rect(0, (h - ch) / 2, w, (h + ch) / 2)
        }
    }
}
