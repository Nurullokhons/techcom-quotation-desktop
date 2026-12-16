package tj.techcom.desktop

import tj.techcom.shared.model.CatalogProduct
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

data class CatalogLoadResult(
    val products: List<CatalogProduct>,
    val error: String? = null
)

object CatalogRepository {
    fun load(): CatalogLoadResult = try {
        val root = File(System.getProperty("user.home"), ".kp-techcom")
        val imageDirectory = File(root, "catalog-images")
        val marker = File(imageDirectory, ".catalog-images-v2")

        if (!marker.exists()) {
            imageDirectory.deleteRecursively()
            imageDirectory.mkdirs()
            val archive = File(root, "catalog-images.zip")
            archive.parentFile?.mkdirs()

            val bundledArchive = CatalogRepository::class.java.getResourceAsStream("/catalog/images.zip")
            if (bundledArchive != null) {
                bundledArchive.use { input ->
                    archive.outputStream().buffered().use { output -> input.copyTo(output) }
                }
            } else {
                archive.outputStream().buffered().use { output ->
                    var index = 0
                    while (true) {
                        val name = "/catalog/images.zip.part" + index.toString().padStart(2, '0')
                        val input = CatalogRepository::class.java.getResourceAsStream(name) ?: break
                        input.use { it.copyTo(output) }
                        index++
                    }
                    require(index > 0) { "Не найден архив изображений каталога" }
                }
            }

            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val output = File(imageDirectory, entry.name).canonicalFile
                        val rootPath = imageDirectory.canonicalPath + File.separator
                        require(output.path.startsWith(rootPath)) { "Недопустимый путь в архиве: ${entry.name}" }
                        output.parentFile?.mkdirs()
                        output.outputStream().buffered().use { stream ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                if (count > 0) stream.write(buffer, 0, count)
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            marker.writeText("ok")
            archive.delete()
        }

        val jsonText = CatalogRepository::class.java
            .getResourceAsStream("/catalog/catalog.json")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Не найден catalog.json")

        val array = JSONObject(jsonText).getJSONArray("products")
        val products = buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                fun nullableString(key: String): String? =
                    if (item.isNull(key)) null else item.optString(key).takeIf { it.isNotBlank() && it != "null" }

                val imageRelative = nullableString("image")
                val imageFile = imageRelative?.let { File(imageDirectory, it) }?.takeIf { it.isFile }

                add(
                    CatalogProduct(
                        id = item.optString("id"),
                        model = item.optString("model"),
                        searchName = item.optString("searchName"),
                        description = item.optString("description"),
                        unit = item.optString("unit", "шт"),
                        dealerPriceUsd = nullableString("dealerPriceUsd"),
                        installerPriceUsd = nullableString("installerPriceUsd"),
                        retailPriceUsd = nullableString("retailPriceUsd"),
                        category = item.optString("category"),
                        subcategory = item.optString("subcategory"),
                        subsubcategory = item.optString("subsubcategory"),
                        imagePath = imageFile?.absolutePath
                    )
                )
            }
        }
        CatalogLoadResult(products)
    } catch (error: Exception) {
        CatalogLoadResult(emptyList(), error.message ?: "Не удалось загрузить каталог")
    }
}
