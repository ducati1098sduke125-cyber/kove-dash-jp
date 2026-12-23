package com.kovedash.app.ui

internal enum class LaunchCheck(val label: String) { YES("許可"), NO("拒否"), ERROR("判定不可") }

internal fun displayVerdict(main: LaunchCheck, original: LaunchCheck, shared: LaunchCheck,
                            plain: LaunchCheck, embedded: Boolean?): String = when {
    main != LaunchCheck.YES -> "通常画面の判定も許可されていません。マップの起動先を確認してください。"
    original == LaunchCheck.YES -> "従来方式の事前判定は通ります。実際の起動と映像受信は別途確認が必要です。"
    original == LaunchCheck.ERROR -> "従来方式の判定に失敗したため比較できません。"
    shared == LaunchCheck.YES -> "PUBLIC追加で事前判定が許可に変わりました。映像受信は未確認です。"
    plain == LaunchCheck.YES -> "PUBLIC＋OWNのみで許可されました。PRESENTATIONの影響が考えられます。"
    shared == LaunchCheck.ERROR || plain == LaunchCheck.ERROR -> "公開画面の判定に失敗しました。"
    embedded == false -> "全方式で起動前に拒否。マップの埋め込み許可がなく、Android標準の制限と一致します。"
    else -> "全方式で起動前に拒否。PUBLICの追加だけでは解決しません。"
}
