# ML Kit bileşenlerini adlarıyla bulup parametresiz kurucularıyla oluşturur; R8 bu kurucuları kullanılmıyor sanıp siler.
-keep class * implements com.google.firebase.components.ComponentRegistrar { void <init>(); }
