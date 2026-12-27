# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable

# Woodstox StAX factories loaded via ServiceLoader by Jackson XmlMapper
-keep class com.ctc.wstx.stax.WstxInputFactory { public <init>(); }
-keep class com.ctc.wstx.stax.WstxOutputFactory { public <init>(); }
-keep class com.ctc.wstx.stax.WstxEventFactory { public <init>(); }

# GPX XML export/import models
-keep class de.tadris.fitness.util.export.gpx.model.** { *; }

# JSON backup serialization models (avoid keeping DAOs, migrations, calculators, etc.)
-keep class de.tadris.fitness.data.backup.model.** { *; }
-keep class de.tadris.fitness.data.WorkoutData { *; }
-keep class de.tadris.fitness.data.Workout { *; }
-keep class de.tadris.fitness.data.WorkoutType { *; }
-keep class de.tadris.fitness.data.WorkoutSample { *; }
-keep class de.tadris.fitness.data.RouteSample { *; }
-keep class de.tadris.fitness.data.HeartRateSample { *; }
-keep class de.tadris.fitness.data.RepetitionSample { *; }
-keep class de.tadris.fitness.data.WorkoutPause { *; }
-keep class de.tadris.fitness.data.WorkoutEvent { *; }
-keep class de.tadris.fitness.data.StepSample { *; }
-keep class de.tadris.fitness.data.Interval { *; }
-keep class de.tadris.fitness.data.IntervalSet { *; }
-keep class de.tadris.fitness.data.ExportTargetConfiguration { *; }

-dontwarn org.codehaus.stax2.validation.XMLValidationSchemaFactory$*
-dontwarn aQute.bnd.annotation.spi.ServiceProvider
-dontwarn com.ctc.wstx.shaded.msv_core.driver.textui.Driver
-dontwarn jakarta.xml.bind.DatatypeConverter
-dontwarn java.beans.ConstructorProperties
-dontwarn java.beans.Transient
-dontwarn javax.xml.bind.DatatypeConverter
-dontwarn org.osgi.framework.BundleActivator
-dontwarn org.osgi.framework.BundleContext
-dontwarn org.osgi.framework.ServiceRegistration
