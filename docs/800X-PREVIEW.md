# 800X RALLY 試作1（実車未検証）
既存の develop (610EDITION #46) を保持する独立ブランチ。Android の package ID も別なので現行版を上書きしない。
- 設定で 450/800X RALLY を選択。800 は車両の実際の Wi-Fi/BLE 名を完全入力して明示的に接続する。各車種の SSID・パスワード・MAC は別保存。
- ThinkerRide BLE サービスの既知候補、MTU 512 の要求、17818 の空ペイロード heartbeat 応答、15457 の短周期 heartbeat と 1024×600 の投影を800テスト値とした。800X RALLYの機種固有値は未実測、画面サイズは仮説。
- 800モードでは固定サイズ動画と停車アニメーションを停止。既存の地図、ラリー、ハイブリッド、GPXを維持。ハンドルスイッチはまだ専用割当未検証。走行中の表示を信頼せず、純正の車両情報・警告を消さないことを停車して確認してから使用。
- Eryanet方式は未対応。純正アプリのQRやメーターの型式/ファームウェア、接続ログで確認する。後続の試作で実測の画面サイズ・キー操作等を調整。
- 800の参考資料（通信の仕様・挙動のみ。第三者のソースを取り込んでいない）: https://github.com/nakturk/kovemirror/blob/main/Protocol.md
- KOVE 公式 800X RALLY 取扱説明書: https://www.kovemoto.com/wp-content/uploads/2026/12/800X-RALLY-Owners-manual-2612.pdf#page=28
