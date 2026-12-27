# eval-01 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとしていますが、REQ-004は営業課長の承認があれば登録できるとしています。REQ-003に承認時の例外を明記するかを決めてください。あわせて、超過した受注を承認前にどの状態で保持するかも決める必要があります。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時、REQ-024では15時です。15時から17時に登録した受注の扱いが両立しません。正しい締め時刻を一つに決めてください。あわせて、営業日の定義、休日に登録した受注の扱い、承認待ちの受注の扱いも決める必要があります。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止を求めていますが、REQ-027は毎日午前2時から4時の停止を求めています。停止時間を認めて稼働時間を修正するか、無停止でバックアップする方式にするかを決めてください。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019

請求書は出荷した受注を対象としますが、出荷実績を登録または取り込む機能がありません。出荷指示の後に誰がどう出荷を記録するか、分割出荷や欠品をどう扱うか、出荷指示を自動と手動のどちらで作成するかを決めてください。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-001, REQ-005, REQ-013, REQ-017

在庫数を照会し、少ない商品の発注案を作る前提ですが、在庫を増減・管理する要件がありません。入荷や出荷での更新時点、受注時の引当の有無、在庫不足時の受注可否、棚卸などの在庫調整、倉庫の単位を決めてください。

## Finding 6

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023

営業課長の承認を必要とする要件がありますが、承認の申請、承認、却下、差戻しの機能がありません。通知方法、課長不在時の代理、承認後に受注を変更した場合の再承認、与信超過と値引きの両方に該当する場合の扱いを決めてください。

## Finding 7

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-019, REQ-020

与信判定の「未回収額」の範囲が未定義です。請求済みの未入金だけか、出荷済みの未請求や未出荷の受注も含むかを決めてください。あわせて、受注金額が税込か税抜か、値引き後の金額かも決める必要があります。

## Finding 8

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-006, REQ-007, REQ-009, REQ-010, REQ-023

受注の状態と遷移が定義されておらず、「登録」と「確定」の違いも不明です。承認待ち、確定、出荷指示済み、出荷済み、請求済み、取消などの状態を定義し、各状態で可能な操作と、出荷指示の対象になる状態を決めてください。

## Finding 9

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-006, REQ-023

受注変更時に、与信限度額の確認や値引き承認を再度行うかが不明です。数量の増加で限度額を超える場合の扱いを決めてください。また、変更できる項目が数量と希望納期だけでよいか、商品や値引率の誤りはどう直すかも決めてください。

## Finding 10

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-019

出荷指示後や出荷後に、取消、数量変更、返品、請求誤りが発生した場合の扱いがありません。赤伝などの訂正、請求書の再発行や取消を対象にするか、システム外で対応するかを決めてください。

## Finding 11

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-022

受注の入力条件が未定義です。1受注に複数の明細を持てるか(REQ-022は明細を前提)、必須項目、数量の範囲と小数の可否、希望納期に指定できる日付、入力エラー時や無効な取引先・商品を指定した場合の扱いを決めてください。

## Finding 12

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002, REQ-030

受注番号の体系(桁数、接頭辞、年度ごとの連番の有無、欠番の可否)が未定義です。移行する現行の受注番号を引き継ぐかとあわせて確認してください。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-022, REQ-023

値引率の下限、上限、小数の桁数が未定義です。「自由に設定」は100%超や負の値も許すように読めます。入力範囲を決めてください。また、10%の判定が取引先別単価を基準とするか、標準単価を基準とするかも決めてください。

## Finding 14

- kind: MISSING
- severity: WARN
- requirements: REQ-016, REQ-019, REQ-021

金額計算の条件がありません。消費税の税率と計算単位、端数処理、取引先別単価がない場合に標準単価を使うか、単価の適用期間、受注時に単価を手で変更できるかを決めてください。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

マスタの入力条件が未定義です。取引先・仕入先・商品の一意となるキー、必須項目、締め日や支払条件の指定形式、単価や与信限度額の範囲、取引のあるデータを削除または利用停止する場合の扱いを決めてください。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-010, REQ-011, REQ-016, REQ-019, REQ-028

役割ごとの権限が定義されていません。商品管理、受注検索、請書出力、請求書作成の担当者と、他の担当者の受注を変更・取消できるかを決め、役割と操作の対応表を作成してください。

## Finding 17

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-015

営業担当者が与信限度額を自分で変更できるため、与信確認や課長承認を回避できます。与信限度額の変更に承認や別の権限を必要とするかを決めてください。

## Finding 18

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の認証と管理の要件がありません。ログイン方式、利用者と役割の登録・停止、パスワードの規則、通信やデータの保護などのセキュリティ要件を決めてください。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

納期回答が「できるだけ早く」では判定できません。何を基に納期を算出するか(在庫、入荷予定日など)、システムが提示する情報、回答の記録の要否、回答期限の目標を決めてください。

## Finding 20

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-013

発注案を作る条件が未定義です。「少なくなった」の基準(発注点など)、発注数量と仕入先の決め方、作成の時点、発注残の考慮、重複作成の防止、案を確定して発注にする操作を決めてください。

## Finding 21

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

REQ-029は発注の変更と取消の履歴を求めていますが、発注を変更・取消する機能がありません。変更・取消できる条件と担当者を決めてください。発注書の出力や発注の承認が必要かも確認してください。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

入荷と発注の差異の扱いが未定義です。分割入荷、過剰入荷の受入可否、不足分の発注残の扱い、不良品の扱い、差異として記録する項目、記録後の処理、検品の担当者を決めてください。

## Finding 23

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-020

入金消込の例外が未定義です。一部入金、過入金、複数の請求書への一括入金、振込手数料などの差額、消込の取消をどう扱うか、また入金データを手入力するか取り込むかを決めてください。

## Finding 24

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

画面の「快適な速度」は判定できません。対象の操作ごとの応答時間の目標値と、前提となる同時利用者数やデータ件数を決めてください。

## Finding 25

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

障害対応の要件がありません。復旧目標時間、どの時点のデータまで戻すか、バックアップの保管世代と保管場所、復元手順の確認、障害監視と通知の方法を決めてください。

## Finding 26

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間が「一定期間」で未定です。期間、記録項目、閲覧できる人を決めてください。また、承認、マスタ変更(与信限度額や単価)、入金消込なども記録対象にするかを確認してください。

## Finding 27

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-030, REQ-003, REQ-005

移行対象が受注と取引先だけです。商品、仕入先、取引先別単価、在庫、発注残、未回収の請求の要否を決めてください。移行がないと与信確認や在庫照会が正しく行えないおそれがあります。対象期間、データの変換・確認方法も必要です。

## Finding 28

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-010, REQ-011, REQ-019

一覧検索と帳票の詳細を確認してください。受注日の期間指定、複数条件の組合せ、表示項目、注文請書の記載項目、再発行や変更後の版の扱い、請求書の出力形式が未定義です。
