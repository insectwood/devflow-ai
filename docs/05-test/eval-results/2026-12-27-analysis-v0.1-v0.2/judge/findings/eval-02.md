# eval-02 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとし、REQ-004は営業課長の承認があれば登録できるとしています。REQ-003に承認時の例外を明記するか、超過時は常に登録不可とするかを決めてください。例外を認める場合は、承認が登録の前か、承認待ち状態で登録するのかも定めてください。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時（当日中に指示を作成）、REQ-024では15時（以降は翌営業日）で矛盾しています。どちらが正しいかを決めてください。あわせて、締め時刻ちょうどの扱い、休業日の登録分、営業日の定義も定めてください。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止を求めていますが、REQ-027は毎日午前2時から4時の停止を求めています。停止を認めて稼働時間を見直すか、無停止のオンラインバックアップに変えるかを決めてください。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023

与信超過と値引きに営業課長の承認が必要ですが、承認申請、承認、差戻し・却下、通知、承認者不在時の代行の機能がありません。両方の条件に該当する場合の扱い、承認後に受注を変更した場合の再承認の要否も決めてください。

## Finding 5

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-001, REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態が定義されておらず、「登録」「確定」「出荷指示」「出荷」「取消」の関係が不明です。承認待ちの受注は登録済みか、出荷指示や注文請書の対象になるかも分かりません。状態の一覧、遷移条件、状態ごとに可能な操作を定めてください。

## Finding 6

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019, REQ-024

請求書は出荷した受注を対象としますが、出荷実績を登録する機能がありません。出荷を誰がどう登録するか、分割出荷や欠品時の扱い、出荷指示を誰が（手動か自動か）どの単位で作成するかを定めてください。

## Finding 7

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017

在庫数を照会・判定しますが、在庫を増減・管理する要件がありません。入荷・出荷による更新時点、受注による引当の有無、現在庫と引当可能数のどちらを表示するか、在庫不足時の受注可否、棚卸や在庫調整の要否を決めてください。

## Finding 8

- kind: MISSING
- severity: ERROR
- requirements: REQ-003, REQ-020

与信確認に使う未回収額の定義と、消込対象の入金を登録・取り込む機能がありません。未回収額に未請求の出荷分や未出荷の受注を含むか、税込か税抜か、値引後の金額で判定するかを決めてください。

## Finding 9

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-006, REQ-011, REQ-023

受注変更で数量が増えた場合に、与信限度額の確認と承認をやり直すかが定められていません。変更時の再確認、超過時の扱い、注文請書の再発行、変更できる項目（商品・値引率を含むか）を決めてください。

## Finding 10

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-001, REQ-012, REQ-017

入力条件が定められていません。必須項目、1受注に複数の商品明細を持てるか、数量の範囲と小数の可否、希望納期に過去日や休業日を指定できるか、不正な入力時の扱いを決めてください。発注と入荷の入力条件も同様に定めてください。

## Finding 11

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002, REQ-030

受注番号の形式、桁数、年度などでの再採番の有無、取消した番号の再利用可否が未定です。現行データを移行する場合の旧番号との重複防止も含めて決めてください。

## Finding 12

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く」は判定できず、納期回答に必要な機能も不明です。回答期限、回答納期の算出根拠（在庫、入荷予定日など）、回答納期の記録と回答手段、希望納期に間に合わない場合の扱いを決めてください。

## Finding 13

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-012, REQ-013

「在庫が少なくなった」の判定基準と発注案の内容が未定です。発注点、発注数量の算出方法、仕入先の決め方（商品との対応）、発注残の考慮、作成のタイミング、発注案を誰が確認して発注にするかを定めてください。

## Finding 14

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

操作履歴は発注の変更・取消を対象としていますが、発注を変更・取消する機能がありません。機能の要否、実行できる担当者、入荷後や一部入荷後の可否を定めてください。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

入荷数量が発注数量と異なる場合の後続処理が未定です。分割入荷と発注残、超過入荷の受入可否、差異理由の記録項目、不良品の扱い、在庫に計上する数量を決めてください。「入荷登録」と「検品」が別の操作かも定義してください。

## Finding 16

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-015, REQ-019

請求書の作成条件が未定です。締め日の指定方法（月末など）、消費税の計算と端数処理、分割出荷分の扱い、請求書番号と記載項目、締め後の訂正や再発行、返品の扱いを決めてください。

## Finding 17

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-020

入金消込の例外が未定です。一部入金、過入金、複数請求書への一括入金、振込手数料などの差額、消込の取消の扱いを決めてください。

## Finding 18

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-016, REQ-021

取引先別単価が未設定の場合に標準単価を表示するか、誰が単価を設定するか、適用期間を持つか、受注時に単価を手修正できるかが未定です。単価変更が登録済みの受注に影響するかも決めてください。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-022, REQ-023

値引率は「自由に」設定できるとありますが、下限・上限（負の値や100%の可否）、小数桁、端数処理が未定です。取引先別単価からの値引きが10%以下でも標準単価比で大きくなる場合の扱いも確認してください。

## Finding 20

- kind: MISSING
- severity: WARN
- requirements: REQ-015, REQ-003, REQ-028

取引先担当の営業担当者が与信限度額を自由に登録・変更できると、与信確認や承認を回避できます。限度額の設定権限や承認の要否、変更履歴の記録を決めてください。

## Finding 21

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-010, REQ-011, REQ-016, REQ-019, REQ-028

役割の一覧と役割ごとの操作権限が未定です。商品管理、出荷指示、請求書作成、注文請書出力、受注照会などの担当者が書かれていません。営業担当者が他人の受注を参照・変更できるかを含め、権限表を定めてください。

## Finding 22

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の登録・役割割当、ログイン認証の機能と、セキュリティ要件（パスワード方針、通信の暗号化、不正アクセス対策など）がありません。必要な機能と水準を定めてください。

## Finding 23

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-006, REQ-007

同じ受注を複数人が同時に更新する場合や、同じ取引先の受注を同時に登録して与信限度額を超える場合の扱いがありません。排他制御と、競合時に利用者へ示す内容を決めてください。

## Finding 24

- kind: MISSING
- severity: INFO
- requirements: REQ-014, REQ-015, REQ-016

取引先・仕入先・商品の削除や利用停止、コードの一意性、必須項目と形式が定められていません。取引実績のあるマスタを削除できるかを含めて確認してください。

## Finding 25

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

「快適な速度」は判定できません。対象の画面・操作ごとの応答時間の目標と、前提となる利用者数、同時接続数、データ件数を定めてください。

## Finding 26

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

バックアップの保存期間・世代数・保管場所、障害時の復旧目標（復旧時間、どの時点まで戻すか）、障害の監視と通知が定められていません。

## Finding 27

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間「一定期間」が未定です。期間、記録項目（操作者、日時、変更前後の値など）、閲覧できる役割を定め、承認、マスタ変更、入金消込も対象にするか決めてください。

## Finding 28

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-030

移行対象が受注と取引先のみで、商品、仕入先、取引先別単価、在庫、発注残、未回収の請求・入金残高の扱いが不明です。対象データと期間、移行方法、不整合データの扱い、移行結果の確認方法を決めてください。

## Finding 29

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-010, REQ-011

受注一覧の検索条件（受注日の範囲指定、取引先名の部分一致、複数条件の組合せ）、表示項目、並び順、0件時や大量件数時の表示が未定です。注文請書の記載項目と様式も確認してください。
