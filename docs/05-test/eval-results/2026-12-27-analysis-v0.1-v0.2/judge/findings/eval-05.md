# eval-05 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとしているが、REQ-004は営業課長の承認があれば登録できるとしている。承認による例外を正とするかを決め、REQ-003に例外条件を明記する必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時（当日中に作成）、REQ-024では15時（以降は翌営業日）となっている。15時より後から17時までの受注の扱いが矛盾するため、締め時刻を一つに決める必要がある。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止を求めているが、REQ-027は毎日午前2時から4時の停止を求めている。計画停止を許容するか、無停止のままバックアップを取得するかを決める必要がある。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019

出荷実績を登録する機能がない。請求書は出荷した受注をまとめるため、誰がどの時点で出荷を登録するか、分割出荷や欠品時の扱いを定義する必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017

在庫数を増減させる仕組みが定義されていない。入荷・出荷による更新、受注による引当の有無、棚卸などの在庫調整、表示する在庫数が実在庫か引当可能数かを決める必要がある。

## Finding 6

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態の種類と遷移が定義されていない。登録、承認待ち、確定、出荷指示済、出荷済、取消などを定め、「登録」と「確定」の違い、各状態で可能な操作（変更・取消・請書出力・出荷指示）を決める必要がある。

## Finding 7

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023

営業課長の承認機能の内容がない。申請、承認、却下、差戻し、通知、不在時の代理、承認待ち受注の扱い、与信超過と値引きが同時に該当する場合の承認方法を定義する必要がある。

## Finding 8

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-015

与信判定の計算条件が不明。未回収額に未出荷や未請求の受注を含むか、税込か税抜か、値引後の金額か、限度額未設定の取引先の扱い、同じ取引先への同時登録時の判定方法を決める必要がある。

## Finding 9

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-006, REQ-023

受注変更時の再チェックが定められていない。数量の増加で与信限度額を超える場合や、承認済みの受注を変更する場合に、与信確認と承認をやり直すかを決める必要がある。

## Finding 10

- kind: MISSING
- severity: WARN
- requirements: REQ-001, REQ-005, REQ-009

在庫が不足する商品を受注する場合の扱いがない。登録を許すか、警告するか、入荷待ちとして管理するかを決める必要がある。

## Finding 11

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-008

「できるだけ早く」は判定できず、納期の決め方も不明。在庫や入荷予定から回答納期をシステムが算出・記録するのか、回答の期限と手段は何かを決める必要がある。

## Finding 12

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-009, REQ-024

出荷指示を自動作成するか担当者が作成するか、誰が作成するかが不明。営業日の定義、希望納期が先の受注、承認待ちや在庫不足の受注を対象にするかも決める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-012, REQ-013

発注案の作成条件が不明。「少なくなった」の基準（発注点など）、作成の時点、発注数量と仕入先の決め方、未入荷の発注の考慮、発注案を確認して発注にする手順を決める必要がある。

## Finding 14

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

発注の変更・取消の機能がないが、REQ-029は発注の変更、取消の履歴保存を求めている。変更・取消ができる条件と担当者、入荷済み分の扱いを定義する必要がある。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

入荷数量が発注と異なる場合の後続処理が不明。分割入荷、超過入荷、不良品の扱い、残数の管理、差異として記録する項目、発注を完了とする条件を決める必要がある。

## Finding 16

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-011, REQ-015, REQ-019

金額計算と帳票の条件が不明。消費税率と端数処理、締め日の指定方法（末日など）、請書と請求書の記載項目、二重請求の防止、再発行の扱いを決める必要がある。

## Finding 17

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-019

出荷後や請求後の例外処理がない。返品、数量や金額の誤りの訂正、請求書の取消・再作成、出荷指示後の取消依頼への対応を定義する必要がある。

## Finding 18

- kind: MISSING
- severity: WARN
- requirements: REQ-020

入金情報の登録方法と消込の例外がない。手入力か取込か、一部入金、過入金、振込手数料の差額、複数請求への一括入金、消込の取消を決める必要がある。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-016, REQ-021, REQ-023

取引先別単価を設定する担当者、適用期間、未設定時に標準単価を使うか、受注時に単価を手で変更できるかが不明。手変更を許す場合は値引き承認の対象にするかも決める必要がある。

## Finding 20

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-022, REQ-023

値引率の入力範囲と小数桁が不明。「自由に」が0～100%を意味するのか、上限を設けるのかを決め、10%超の判定に使う基準価格も定義する必要がある。

## Finding 21

- kind: MISSING
- severity: ERROR
- requirements: REQ-010, REQ-016, REQ-019, REQ-021, REQ-028

役割ごとの権限が定義されていない。営業、営業課長、購買、倉庫、経理などの役割と操作の対応表、商品や単価の管理者、請求書作成の担当者、他の担当者の受注を参照・変更できるかを決める必要がある。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-015

営業担当者が与信限度額を変更できるため、限度額を自ら引き上げて与信確認や承認を回避できる。変更に承認を要するか、担当を別の役割にするかを確認する必要がある。

## Finding 23

- kind: MISSING
- severity: WARN
- requirements: REQ-001, REQ-002, REQ-012, REQ-014, REQ-015, REQ-016

入力条件が定められていない。必須項目、数量や金額の範囲、過去の希望納期の可否、1受注の複数明細、取引先・仕入先・商品コードの一意性と形式、受注番号の形式を決める必要がある。

## Finding 24

- kind: MISSING
- severity: INFO
- requirements: REQ-014, REQ-015, REQ-016

取引先、仕入先、商品の削除や利用停止の扱いがない。取引終了や廃番の場合に新規登録を止める方法と、過去データの参照方法を確認したい。

## Finding 25

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-009

複数の利用者が同じ受注を同時に操作する場合や、変更中に出荷指示が作成される場合の扱いがない。排他制御と利用者への通知方法を決める必要がある。

## Finding 26

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

「快適な速度」は判定できない。対象の画面・操作ごとの応答時間の目標と、前提となる同時利用者数やデータ件数を決める必要がある。

## Finding 27

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の認証やパスワード方針、通信とデータの保護など、セキュリティの要件がない。ログイン方式と社外からの利用の有無を含めて定義する必要がある。

## Finding 28

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

障害時の復旧目標（どの時点まで、何時間以内）、バックアップの保存世代と保管場所、復元手順、監視や障害通知の運用が定められていない。

## Finding 29

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の「一定期間」と記録項目、参照できる人が不明。承認、与信限度額や単価の変更、入金消込も監査の対象にするかを決める必要がある。

## Finding 30

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-030

移行対象の期間や状態、移行方法、検証方法が不明。商品、仕入先、在庫、未回収額、取引先別単価、未完了の発注も移行しないと業務を開始できないおそれがあるため、範囲を確認する必要がある。
