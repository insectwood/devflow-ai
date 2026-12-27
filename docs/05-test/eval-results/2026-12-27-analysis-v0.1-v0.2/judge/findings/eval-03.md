# eval-03 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとし、REQ-004は営業課長の承認があれば登録できるとしている。超過時は承認を条件に登録可とするのか、承認前は仮登録などの状態で保持するのかを決め、REQ-003に例外条件を明記する必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

REQ-009は17時までの受注を当日中に出荷指示するとし、REQ-024は締め時刻を15時として以降は翌営業日としている。締め時刻を一つに統一する必要がある。あわせて、ちょうど締め時刻の扱い、休業日の受注、営業日カレンダー、承認待ち受注の扱いも決めること。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止を求めているが、REQ-027は毎日午前2時から4時の停止を定めている。計画停止を認めて稼働時間を見直すか、無停止でバックアップを取得する方式にするかを決める必要がある。

## Finding 4

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-001, REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態と遷移が定義されていない。「登録」と「確定」の違い、承認待ち・出荷指示済・出荷済・取消などの状態、各状態で可能な操作（変更、取消、出荷指示、請書発行、検索条件）を決める必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023

営業課長が承認を行う機能の要件がない。承認の申請、通知、承認と却下、却下後の扱い、不在時の代理、与信超過と値引き超過が重なる場合の承認方法を定める必要がある。

## Finding 6

- kind: MISSING
- severity: ERROR
- requirements: REQ-003, REQ-004, REQ-006, REQ-023

受注変更時の再チェックが定められていない。数量変更で与信限度額を超える場合や、承認済みの受注を変更する場合に、与信確認と承認をやり直すかを決める必要がある。変更できる項目が数量と希望納期だけでよいか（値引率、単価、商品など）も確認すること。

## Finding 7

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-015

与信確認の計算条件が不明。「未回収額」に未請求の出荷分や未出荷の受注を含めるか、金額は税込か税抜か、値引後の金額か、限度額が未設定の取引先の扱い、同じ取引先への同時登録時の判定方法を決める必要がある。

## Finding 8

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-009, REQ-013, REQ-017, REQ-019

出荷実績の登録と在庫数を増減する機能がない。在庫照会、発注案、請求は在庫数や出荷済の情報を前提としている。出荷の登録者と方法、入荷・出荷による在庫更新、引当の有無、棚卸などの在庫調整を定める必要がある。

## Finding 9

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-005, REQ-009, REQ-024

出荷指示の作成方法が不明。自動か手動か、担当者、指示の単位、出力形式と渡し先、在庫不足時の扱い（受注可否、分割出荷、保留）を決める必要がある。

## Finding 10

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-006, REQ-012

受注・発注の入力条件が不明。必須項目、複数明細の可否、数量の範囲と小数の可否、希望納期や入荷予定日に過去日や休業日を指定できるか、納品先の指定が必要かを決める必要がある。

## Finding 11

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

マスタの入力条件と運用が不明。取引先・仕入先・商品のコードと一意性、重複登録の防止、必須項目と形式、締め日の指定方法、削除や利用停止の扱い、単価変更が既存受注に影響するかを決める必要がある。

## Finding 12

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-010, REQ-011, REQ-016, REQ-018, REQ-019, REQ-028

役割ごとの権限が定義されていない。商品管理、受注照会、請書出力、差異記録、請求書作成などは実行者が不明なものがある。役割の一覧と、機能ごとの参照・登録・変更・承認の可否、担当外の取引先の受注を扱えるかを決める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-004, REQ-015

営業担当者が与信限度額を自ら登録・変更できるため、限度額を引き上げれば超過時の承認を回避できる。限度額の変更に承認や権限の制限を設けるかを確認する必要がある。

## Finding 14

- kind: MISSING
- severity: WARN
- requirements: REQ-028, REQ-029

利用者の認証と管理の要件がない。ログイン方法、利用者と役割の登録・変更・停止、パスワードなどの認証ルール、通信やデータの保護を定める必要がある。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-022, REQ-023

値引率の入力条件が不明。「自由に設定」でも下限・上限（マイナスや100%の可否）、小数の桁数、値引後金額の端数処理を決める必要がある。単価を直接変更して承認を回避できるかも確認すること。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-016, REQ-021

単価の決定ルールが不足している。取引先別単価がない場合に標準単価を使うか、単価を設定する権限者、適用期間の有無、受注時に手修正できるかを決める必要がある。

## Finding 17

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く」は判定できず、システムの機能も不明。回答期限の目標、納期の算出根拠（在庫、入荷予定など）、回答手段、回答内容を記録するかを決める必要がある。

## Finding 18

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-012, REQ-013

発注案の作成条件が不明。「在庫が少ない」の基準（商品ごとの発注点など）、発注残の考慮、作成の時期、発注数量と仕入先の決め方（商品と仕入先の対応）、発注案を確認して発注にする手順を決める必要がある。

## Finding 19

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

REQ-029は発注の変更・取消の履歴保存を求めているが、発注を変更・取消する機能の要件がない。実行者、可能な時期（入荷前後）、仕入先への発注書の出力要否を定める必要がある。

## Finding 20

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

入荷と検品の例外処理が不明。分割入荷、超過入荷、不良品や品違いの扱い、差異記録後の対応（発注残の継続や打切り）、どの数量を在庫に計上するか、誤登録の訂正方法を決める必要がある。

## Finding 21

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-019

請求書の作成条件が不明。消費税の計算と端数処理、分割出荷分の扱い、締め日が休業日の場合、二重請求の防止、訂正と再発行、出力形式、インボイス制度への対応要否を決める必要がある。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-020

入金消込の条件が不明。入金データの登録方法、一部入金、過入金、振込手数料の差額、複数請求書への一括入金、消込の取消を決める必要がある。

## Finding 23

- kind: MISSING
- severity: WARN
- requirements: REQ-019, REQ-020

出荷後の返品、数量誤り、値引きの訂正を扱う要件がない。対象とするか、対象の場合は在庫、請求、未回収額への反映方法を定める必要がある。

## Finding 24

- kind: MISSING
- severity: INFO
- requirements: REQ-014, REQ-017

仕入先の支払条件を登録するが、それを使う買掛・支払の機能がない。本システムの対象外か確認し、対象外なら会計システムなどとの連携の要否を決めるとよい。

## Finding 25

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002, REQ-030

受注番号の桁数と体系、取消した番号の欠番の扱い、移行する受注の番号を引き継ぐかを確認する必要がある。

## Finding 26

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025, REQ-010

性能の基準がなく判定できない。主な画面と検索・帳票の目標応答時間、同時利用者数、受注件数などのデータ量と増加見込みを決める必要がある。

## Finding 27

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

バックアップの保存世代と期間、保管場所、復元手順、障害時にどの時点まで戻すか、復旧までの目標時間、監視と障害通知の要件がない。これらを定める必要がある。

## Finding 28

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間が「一定期間」で不明。期間、記録項目（操作者、日時、変更前後の値）、参照できる人を決める必要がある。与信限度額や単価の変更、承認操作も対象にするか確認すること。

## Finding 29

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-030, REQ-003, REQ-005

移行範囲が不足している可能性がある。受注の対象期間と状態に加え、商品、仕入先、取引先別単価、在庫、発注残、未回収額の移行要否を決める必要がある。データの変換、整合確認、切替方法も定めること。
