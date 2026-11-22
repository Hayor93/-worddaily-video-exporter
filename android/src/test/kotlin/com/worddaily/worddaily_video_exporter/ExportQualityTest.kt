package com.worddaily.worddaily_video_exporter
import org.junit.Assert.*
import org.junit.Test
class ExportQualityTest {
 @Test fun retainsOriginal1024Logo() { assertEquals(1,ExportQuality.logoSampleSize(1024,1024));assertEquals(4,ExportQuality.logoSampleSize(8192,8192));assertEquals(4,ExportQuality.logoSampleSize(8192,64)) }
 @Test fun lowBitrateDoesNotBlurNewOverlay() {
  assertEquals(8_709_120,ExportQuality.bitrate(1920,1080,30.0,1_000_000));assertEquals(8_709_120,ExportQuality.bitrate(1080,1920,30.0,1_000_000))
  assertEquals(12_000_000,ExportQuality.bitrate(1920,1080,30.0,12_000_000));assertEquals(17_418_240,ExportQuality.bitrate(1920,1080,60.0,null))
 }
 @Test fun saneBoundsAndMissingMetadata() {
  assertEquals(256_000,ExportQuality.bitrate(144,144,null,null));assertEquals(8_709_120,ExportQuality.bitrate(1920,1080,Double.NaN,-1));assertEquals(100_000_000,ExportQuality.bitrate(7680,4320,120.0,null))
 }
 @Test fun transparentAndOpaqueWhiteMargins() {
  val transparent=IntArray(25);transparent[12]=0xff0066ff.toInt();assertEquals(LogoPixelBounds(2,2,3,3),LogoContentBounds.find(transparent,5,5))
  val white=IntArray(25){-1};white[12]=0xff0066ff.toInt();assertEquals(LogoPixelBounds(2,2,3,3),LogoContentBounds.find(white,5,5));assertEquals(-1,white[0])
  val paper=IntArray(25){0xffececea.toInt()};paper[12]=0xff0066ff.toInt();assertEquals(LogoPixelBounds(2,2,3,3),LogoContentBounds.find(paper,5,5))
 }
 @Test fun retainsNonWhiteCanvasAndBlankLogo() {
  val black=IntArray(25){0xff000000.toInt()};black[12]=-1;assertEquals(LogoPixelBounds(0,0,5,5),LogoContentBounds.find(black,5,5))
  assertEquals(LogoPixelBounds(0,0,5,5),LogoContentBounds.find(IntArray(25){-1},5,5))
 }
}
